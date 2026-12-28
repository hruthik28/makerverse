"""Read-only resource samples from verified disposable Compose containers."""
import datetime
import json
import os
import re
import subprocess
import threading
import time

PROJECT = r'makerverse-e2e-[0-9a-f]{32}'
ENDPOINTS = {'default': 'npipe:////./pipe/docker_engine',
             'desktop-linux': 'npipe:////./pipe/dockerDesktopLinuxEngine',
             'unix': 'unix:///var/run/docker.sock'}
SQL = """SELECT json_build_object(
    'connections', count(*),
    'active', count(*) FILTER (WHERE state = 'active'),
    'idleInTransaction', count(*) FILTER (WHERE state LIKE 'idle in transaction%'),
    'lockWaits', count(*) FILTER (WHERE wait_event_type = 'Lock'),
    'ioWaits', count(*) FILTER (WHERE wait_event_type = 'IO'),
    'serverConnections', (SELECT count(*) FROM pg_stat_activity
      WHERE backend_type = 'client backend' AND pid <> pg_backend_pid()),
    'maxConnections', current_setting('max_connections')::int)
  FROM pg_stat_activity
  WHERE backend_type = 'client backend' AND datname = current_database()
    AND pid <> pg_backend_pid()"""

# Return only fixed labels, never SQL text or parameter values.
LOCK_SQL = """SELECT coalesce(json_agg(row_to_json(t)), '[]'::json) FROM (
 SELECT a.wait_event AS event, CASE
  WHEN a.query ILIKE '%rate_limit_bucket%' THEN 'rate_limit'
  WHEN a.query ILIKE '%database_clock%' THEN 'database_clock'
  WHEN a.query ILIKE '%auth_session%' THEN 'auth_session'
  WHEN a.query ILIKE '%mutation_recovery%' THEN 'mutation_recovery'
  WHEN a.query ILIKE '%project%' THEN 'project'
  WHEN a.query ILIKE '%pg_advisory%' THEN 'advisory'
  ELSE 'other' END AS category, b.state AS blocker_state,
 CASE WHEN b.query ILIKE '%rate_limit_bucket%' THEN 'rate_limit'
      WHEN b.query ILIKE '%database_clock%' THEN 'database_clock'
      WHEN b.query ILIKE '%auth_session%' THEN 'auth_session'
      WHEN b.query ILIKE '%mutation_recovery%' THEN 'mutation_recovery'
      WHEN b.query ILIKE '%project%' THEN 'project' ELSE 'other' END AS blocker_category,
 substring(b.query from '^[A-Za-z]+') AS blocker_command,
 coalesce(substring(b.query from '(?i)(?:FROM|INTO|UPDATE)\\s+(?:public\\.)?([a-z_]+)'), 'none') AS blocker_table,
 count(*) AS count
 FROM pg_stat_activity a LEFT JOIN LATERAL unnest(pg_blocking_pids(a.pid)) p(pid) ON true
 LEFT JOIN pg_stat_activity b ON b.pid=p.pid
 WHERE a.datname=current_database() AND a.wait_event_type='Lock'
 GROUP BY 1,2,3,4,5,6) t"""


class ResourceError(Exception):
    pass


def memory_bytes(value):
    match = re.fullmatch(r'([0-9]+(?:\.[0-9]+)?)(B|KiB|MiB|GiB|TiB|kB|MB|GB|TB)', value.strip())
    if not match:
        raise ResourceError('invalid_memory')
    units = dict(B=1, KiB=1024, MiB=1024**2, GiB=1024**3, TiB=1024**4,
                 kB=1000, MB=1000**2, GB=1000**3, TB=1000**4)
    return int(float(match[1]) * units[match[2]])


class Sampler:
    def __init__(self, project, interval=5):
        if not re.fullmatch(PROJECT, project):
            raise ResourceError('invalid_project')
        self.project, self.interval = project, interval
        self.env = {k: v for k, v in os.environ.items() if k not in
                    ('DOCKER_HOST', 'DOCKER_CONTEXT', 'DOCKER_TLS_VERIFY', 'DOCKER_CERT_PATH')}
        self.samples, self.errors = [], []
        self.stop_event = threading.Event()
        self.thread = None
        context = self.command('context', 'show').strip()
        if context not in ('default', 'desktop-linux'):
            raise ResourceError('nonlocal_context')
        endpoint = self.command('context', 'inspect', context, '--format', '{{.Endpoints.docker.Host}}').strip()
        if endpoint not in ENDPOINTS.values():
            raise ResourceError('nonlocal_endpoint')
        self.context = context
        ids = self.docker('ps', '--filter', 'status=running', '--filter',
                          'label=com.docker.compose.project=' + project, '--format', '{{.ID}}').splitlines()
        self.containers = {}
        for ident in ids:
            if not re.fullmatch('[0-9a-f]{12,64}', ident):
                raise ResourceError('invalid_container_id')
            fields = self.docker('inspect', '--format',
                '{{.Id}}|{{.Name}}|{{index .Config.Labels "com.docker.compose.project"}}|'
                '{{index .Config.Labels "com.docker.compose.service"}}|{{.State.Running}}', ident).strip().split('|')
            if len(fields) != 5:
                raise ResourceError('invalid_container_metadata')
            full_id, name, label, service, running = fields
            if label != project or running != 'true' or not re.fullmatch('[0-9a-f]{64}', full_id):
                raise ResourceError('container_identity_mismatch')
            if service in ('app', 'database'):
                if name != '/' + project + '-' + service + '-1' or service in self.containers:
                    raise ResourceError('container_identity_mismatch')
                self.containers[service] = full_id
        if set(self.containers) != {'app', 'database'}:
            raise ResourceError('required_containers_missing')

    def command(self, *args):
        try:
            result = subprocess.run(['docker', *args], env=self.env, capture_output=True,
                                    text=True, timeout=20, check=False)
        except (OSError, subprocess.TimeoutExpired):
            raise ResourceError('docker_unavailable') from None
        if result.returncode:
            # Docker/psql stderr can contain configuration details. Never publish it.
            raise ResourceError('docker_command_failed')
        return result.stdout

    def docker(self, *args):
        return self.command('--context', self.context, *args)

    def sample(self, phase):
        try:
            ids = list(self.containers.values())
            stats = self.docker('stats', '--no-stream', '--format', '{{json .}}', *ids)
            rows = [json.loads(line) for line in stats.splitlines() if line.strip()]
            result = {}
            for service, ident in self.containers.items():
                matches = [row for row in rows if ident.startswith(row.get('ID', '')) and row.get('ID')]
                if len(matches) != 1:
                    raise ResourceError('stats_identity_mismatch')
                row = matches[0]
                cpu = re.fullmatch(r'([0-9]+(?:\.[0-9]+)?)%', row['CPUPerc'])
                if not cpu:
                    raise ResourceError('invalid_cpu')
                used, limit = row['MemUsage'].split(' / ')
                result[service] = dict(cpuPercent=float(cpu[1]), memoryBytes=memory_bytes(used),
                                       memoryLimitBytes=memory_bytes(limit))
            raw = self.docker('exec', '-e', 'PGOPTIONS=-c default_transaction_read_only=on',
                self.containers['database'], 'psql', '-X', '-w', '-q', '-A', '-t',
                '-v', 'ON_ERROR_STOP=1', '-U', 'postgres', '-d', 'makerverse', '-c', SQL)
            db = json.loads(raw)
            keys = {'connections', 'active', 'idleInTransaction', 'lockWaits', 'ioWaits',
                    'serverConnections', 'maxConnections'}
            if set(db) != keys or any(type(v) is not int or v < 0 for v in db.values()):
                raise ResourceError('invalid_database_metrics')
            locks = []
            if db['lockWaits']:
                raw_locks = self.docker('exec', '-e', 'PGOPTIONS=-c default_transaction_read_only=on',
                    self.containers['database'], 'psql', '-X', '-w', '-q', '-A', '-t',
                    '-v', 'ON_ERROR_STOP=1', '-U', 'postgres', '-d', 'makerverse', '-c', LOCK_SQL)
                locks = json.loads(raw_locks)
            self.samples.append(dict(phase=phase, at=datetime.datetime.now(datetime.timezone.utc).isoformat(),
                                     containers=result, database=db, lockCategories=locks))
        except (ResourceError, ValueError, KeyError, TypeError, AttributeError):
            self.errors.append(dict(phase=phase, error='resource_sample_failed'))

    def start(self):
        self.sample('before')
        def collect():
            while not self.stop_event.wait(self.interval):
                self.sample('load')
        self.thread = threading.Thread(target=collect, daemon=True)
        self.thread.start()

    def stop(self):
        self.stop_event.set()
        if self.thread:
            self.thread.join(timeout=65)
            if self.thread.is_alive():
                self.errors.append(dict(phase='stop', error='sampler_timeout'))
                return
        self.sample('after')

    def report(self):
        peaks = {}
        if self.samples:
            for service in ('app', 'database'):
                peaks[service] = dict(
                    cpuPercent=max(s['containers'][service]['cpuPercent'] for s in self.samples),
                    memoryBytes=max(s['containers'][service]['memoryBytes'] for s in self.samples))
            peaks['databaseSessions'] = {key: max(s['database'][key] for s in self.samples)
                for key in ('connections', 'serverConnections', 'active', 'idleInTransaction', 'lockWaits', 'ioWaits')}
        return dict(scope='PASS_LOCAL' if len(self.samples) >= 3 and not self.errors
                    and any(s['phase'] == 'load' for s in self.samples) else 'INCOMPLETE_LOCAL',
                    intervalSeconds=self.interval, samples=self.samples, errors=self.errors, peaks=peaks,
                    limits='Container CPU/memory and database session/wait snapshots; no provider capacity claim.')
