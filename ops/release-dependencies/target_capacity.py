"""Offline OD-07 planning and structural verification. Execution is disabled."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import stat
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/release-dependencies'))
sys.path.insert(0, str(ROOT / 'ops/release-resolution'))
sys.path.insert(0, str(ROOT / 'ops/readiness'))
import capacity as c
import coverage as variants
import evaluate as trust

CONFIG = ROOT / 'ops/release-dependencies/workloads.json'
ACTION = 'od07-target-measurement'
MAX_FILE = 64 * 1024 * 1024
MAX_TREE = 512 * 1024 * 1024
MAX_FILES = 4096


def timestamp(value):
    if not isinstance(value, str) or not re.fullmatch(
            r'\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d{1,6})?(?:Z|[+-](?:[01]\d|2[0-3]):[0-5]\d)', value):
        raise ValueError('RFC 3339 timestamp with timezone required')
    return c.stamp(value)


def git(*args):
    return subprocess.check_output(['git', '-c', 'core.fsmonitor=false', *args], cwd=ROOT,
                                   stderr=subprocess.DEVNULL, text=True).strip()


def commit():
    return git('rev-parse', 'HEAD')


def clean_source():
    if git('status', '--porcelain', '--untracked-files=normal'):
        raise ValueError('Clean committed checkout required')


def plain_path(path):
    path = Path(path)
    if '..' in path.parts:
        raise ValueError('Traversal prohibited')
    absolute = path.absolute()
    if absolute.resolve() != absolute:
        raise ValueError('Link or junction prohibited')
    return absolute


def external(path):
    path = plain_path(path)
    common = Path(git('rev-parse', '--path-format=absolute', '--git-common-dir')).resolve()
    if path.is_relative_to(ROOT) or path.is_relative_to(common.parent):
        raise ValueError('Private paths must be outside the checkout')
    return path


def open_regular(path):
    if os.name != 'posix':
        return os.open(path, os.O_RDONLY | getattr(os, 'O_NOFOLLOW', 0))
    # Walk each directory with no-follow descriptors to avoid a parent swap.
    directory = os.open('/', os.O_RDONLY | os.O_DIRECTORY)
    try:
        for part in path.parts[1:-1]:
            child = os.open(part, os.O_RDONLY | os.O_DIRECTORY | os.O_NOFOLLOW, dir_fd=directory)
            os.close(directory)
            directory = child
        return os.open(path.name, os.O_RDONLY | os.O_NOFOLLOW, dir_fd=directory)
    finally:
        os.close(directory)


def regular_bytes(path, limit=MAX_FILE):
    path = plain_path(path)
    before = path.lstat()
    if not stat.S_ISREG(before.st_mode) or before.st_nlink != 1 or before.st_size > limit:
        raise ValueError('Unsafe or oversized file')
    fd = open_regular(path)
    with os.fdopen(fd, 'rb') as f:
        opened = os.fstat(f.fileno())
        if (opened.st_dev, opened.st_ino, opened.st_nlink) != (before.st_dev, before.st_ino, 1):
            raise ValueError('File substituted')
        data = f.read(before.st_size + 1)
        after = os.fstat(f.fileno())
    current = path.lstat()
    if ((current.st_dev, current.st_ino, current.st_nlink) != (before.st_dev, before.st_ino, 1) or
            len(data) != before.st_size or len(data) > limit or
            (after.st_size, after.st_mtime_ns, after.st_ctime_ns) !=
            (opened.st_size, opened.st_mtime_ns, opened.st_ctime_ns)):
        raise ValueError('File changed while reading')
    return data


def sha(data):
    return hashlib.sha256(data).hexdigest()


def private_dir(path):
    path = plain_path(path)
    info = path.stat()
    if (not stat.S_ISDIR(info.st_mode) or
            (os.name == 'posix' and (info.st_uid != os.geteuid() or info.st_mode & 0o077))):
        raise ValueError('Owner-only directory required')
    return path


def relative_name(name):
    if (not isinstance(name, str) or not name or '\\' in name or ':' in name or
            not re.fullmatch(r'[A-Za-z0-9._/-]+', name) or
            name.startswith('/') or any(p in ('', '.', '..') for p in name.split('/'))):
        raise ValueError('Invalid relative path')
    return name


def plan(config=None):
    config = config or c.read(CONFIG)
    jobs = []
    for repeat in range(1, config['repetitions'] + 1):
        for name, profile in config['profiles'].items():
            for phase, spec in config['phases'].items():
                if phase in profile.get('phases', config['phases']):
                    jobs.append(dict(repetition=repeat, profile=name, phase=phase,
                                     seconds=spec['seconds'], concurrency=profile['concurrency']))
    return dict(schemaVersion=1, status=config['status'], workloadSha256=c.digest(CONFIG),
                sourceCommit=commit(), sourceIdentity=c.source_identity(), jobs=jobs,
                variants=variants.cases(), targetExecutionAuthorized=False)


def authorization_snapshot(policy, pin, record_id):
    """Verify the exact pinned bytes in a private snapshot, including referenced records."""
    if not re.fullmatch('[0-9a-f]{64}', pin or '') or not re.fullmatch(r'[A-Za-z0-9][A-Za-z0-9._-]{0,127}', record_id):
        raise ValueError('Invalid policy pin or record identifier')
    policy = external(policy)
    raw = regular_bytes(policy, 1024 * 1024)
    if sha(raw) != pin:
        raise ValueError('Policy pin mismatch')
    doc = c.parse(raw.decode('utf-8-sig'))
    if (set(doc) != {'schemaVersion', 'records', 'keys'} or not isinstance(doc['records'], list)
            or not 1 <= len(doc['records']) <= 128):
        raise ValueError('Invalid policy')
    files = {}

    def fetch(ref):
        if len(files) >= 256:
            raise ValueError('Policy reference limit exceeded')
        if set(ref) != {'path', 'sha256'} or not re.fullmatch('[0-9a-f]{64}', ref['sha256']):
            raise ValueError('Invalid reference')
        name = relative_name(ref['path'])
        data = regular_bytes(policy.parent / name, 1024 * 1024)
        if (sha(data) != ref['sha256'] or name.casefold() in {n.casefold() for n in files}
                or name.casefold() == 'policy.json'):
            raise ValueError('Duplicate or changed reference')
        files[name] = data
        return c.parse(data.decode('utf-8-sig'))

    for ref in doc['records']:
        record = fetch(ref)
        for evidence in record['evidence']:
            fetch(evidence)
    with tempfile.TemporaryDirectory(prefix='od07-policy-') as tmp:
        root = Path(tmp)
        (root / 'policy.json').write_bytes(raw)
        for name, data in files.items():
            target = root / name
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(data)
        records = trust.trusted_records(root, root / 'policy.json', pin)
        if record_id not in records:
            raise ValueError('Missing signed authorization')
        record = records[record_id][0]
        scope = c.read(trust.verify_artifact(root, record['evidence'][0]))
    return record, scope


def authorize(policy, pin, record_id, environment, adapter_hash, now):
    record, scope = authorization_snapshot(policy, pin, record_id)
    env_bytes = regular_bytes(external(environment), 1024 * 1024)
    meta = c.parse(env_bytes.decode('utf-8-sig'))
    c.preflight(meta, c.read(CONFIG), c.source_identity())
    if type(meta['schemaVersion']) is not int:
        raise ValueError('Invalid environment schema version')
    if now.tzinfo is None or now.utcoffset() is None:
        raise ValueError('Timezone-aware clock required')
    for value in (record['verifiedAt'], record.get('expiresAt'), meta['windowStart'], meta['windowEnd']):
        timestamp(value)
    if meta['environmentKind'] != 'representative-isolated':
        raise ValueError('Isolated representative environment required')
    if (record['kind'] != 'authorization' or record['gate'] != 'resource-target' or
            record.get('authorizedAction') != ACTION or
            record['sourceIdentity'] != c.source_identity() or
            record['registrySha256'] != trust.registry_identity(c.read(ROOT / 'ops/readiness/requirements.json')) or
            record.get('environmentId') != meta['environmentId'] or
            record['authorityReference'] != meta['authorizationReference'] or
            len(record['evidence']) != 1 or not record.get('expiresAt') or
            not timestamp(record['verifiedAt']) <= now < timestamp(record['expiresAt']) or
            not timestamp(meta['windowStart']) <= now < timestamp(meta['windowEnd']) or
            timestamp(meta['windowEnd']) > timestamp(record['expiresAt'])):
        raise ValueError('Authorization scope or time mismatch')
    nonce = scope.get('executionId')
    if not isinstance(nonce, str) or not re.fullmatch(r'[A-Za-z0-9][A-Za-z0-9._-]{0,127}', nonce):
        raise ValueError('Signed execution identifier required')
    paper = scope.get('privatePaperAuthorizationReference')
    c.reference(paper)
    if paper == meta['authorizationReference']:
        raise ValueError('Separate private Paper authorization required')
    expected = dict(schemaVersion=1, action=ACTION, executionId=nonce, sourceCommit=commit(),
                    sourceIdentity=c.source_identity(), workloadSha256=c.digest(CONFIG),
                    environmentSha256=sha(env_bytes), adapterSha256=adapter_hash,
                    runnerSha256=c.digest(Path(__file__)), environmentId=meta['environmentId'],
                    privatePaperAuthorizationReference=paper)
    if scope != expected or type(scope['schemaVersion']) is not int:
        raise ValueError('Signed execution scope mismatch')
    claim = sha((record['authorityIdentity'] + '\0' + nonce).encode())
    return meta, claim, paper


def check_receipt(receipt, meta):
    expected = dict(schemaVersion=1, environmentId=meta['environmentId'],
                    sourceIdentity=meta['sourceIdentity'], artifactSha256=meta['artifactSha256'],
                    configurationSha256=meta['configurationSha256'], productionAccess=False,
                    permissionsVerified=True, cleanupReady=True, paperPrivateAuthorized=True)
    if (receipt != expected or any(type(receipt[k]) is not type(v) for k, v in expected.items())):
        raise ValueError('Collector preflight controls mismatch')


def safe_file(root, name):
    if not isinstance(name, str) or not re.fullmatch(r'[A-Za-z0-9_-]+\.[A-Za-z0-9]+', name):
        raise ValueError('Invalid artifact name')
    path = plain_path(root / name)
    regular_bytes(path)
    return path


def tree_files(root):
    root = plain_path(root)
    private_dir(root)
    files = []
    size = 0
    names = set()
    directories = set()
    entries = 0
    for path in root.rglob('*'):
        entries += 1
        if entries > MAX_FILES * 2:
            raise ValueError('Evidence entry limit exceeded')
        plain_path(path)
        info = path.lstat()
        name = path.relative_to(root).as_posix()
        relative_name(name)
        if name.casefold() in names:
            raise ValueError('Ambiguous artifact name')
        names.add(name.casefold())
        if stat.S_ISDIR(info.st_mode):
            private_dir(path)
            directories.add(path)
            continue
        if (not stat.S_ISREG(info.st_mode) or info.st_nlink != 1 or info.st_size > MAX_FILE or
                (os.name == 'posix' and (info.st_uid != os.geteuid() or info.st_mode & 0o077))):
            raise ValueError('Unsafe artifact')
        size += info.st_size
        files.append(path)
        if size > MAX_TREE or len(files) > MAX_FILES:
            raise ValueError('Evidence size limit exceeded')
    parents = {parent for path in files for parent in path.parents if parent != root and parent.is_relative_to(root)}
    if directories != parents:
        raise ValueError('Unexpected empty evidence directory')
    return sorted(files)


SECRET = re.compile(rb'(?i)(-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----|'
                    rb'\b(?:gh[pousr]_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|AKIA[A-Z0-9]{16})\b|'
                    rb'(?:postgres(?:ql)?|mysql)://[^\s/"\\]+:[^\s@"\\]+@|'
                    rb'"(?:password|accessToken|secretKey|authorization|cookie)"\s*:\s*"[^"]+")')


def scan_payload(root):
    files = tree_files(root)
    names = {p.relative_to(root).as_posix() for p in files}
    required = {'observations.jsonl', 'telemetry.json', 'traces.json'}
    if not required <= names or any(n not in required and not re.fullmatch(
            r'raw/[A-Za-z0-9_-]+\.(?:json|jsonl|txt)', n) for n in names):
        raise ValueError('Unexpected collector output')
    for path in files:
        data = regular_bytes(path)
        data.decode('utf-8')
        if SECRET.search(data):
            raise ValueError('Potential secret in collector output')


def telemetry_check(path, rows, root):
    data = c.read(path)
    if set(data) != {'schemaVersion', 'runtime', 'database', 'infrastructure', 'limitations',
                     'datasetSeed', 'catalogueSha256', 'scenarioSha256', 'overheadReference', 'phases'} or data['schemaVersion'] != 1:
        raise ValueError('Invalid telemetry schema')
    versions = {'runtime': {'application', 'java', 'driver'}, 'database': {'engine', 'version', 'pool'},
                'infrastructure': {'platform', 'version', 'topology', 'limitsReference'}}
    for key, fields in versions.items():
        if not isinstance(data[key], dict) or set(data[key]) != fields:
            raise ValueError('Missing version or topology')
        for value in data[key].values():
            c.reference(value)
    for key in ('limitations', 'datasetSeed', 'overheadReference'):
        c.reference(data[key])
    for key in ('catalogueSha256', 'scenarioSha256'):
        if not isinstance(data[key], str) or not re.fullmatch('[0-9a-f]{64}', data[key]):
            raise ValueError('Invalid fingerprint')
    groups = {}
    for row in rows:
        groups.setdefault((row['runId'], row['profile'], row['phase']), []).append(row)
    seen = set()
    for phase in data['phases']:
        fields = {'runId', 'profile', 'phase', 'requestCount', 'elapsedSeconds', 'unexpectedErrors',
                  'dbPoolPeak', 'dbConnectionsPeak', 'queuePeak', 'heapPeakBytes', 'nonHeapPeakBytes',
                  'containerPeakBytes', 'cpuIntervalMs', 'recoveryVerified', 'cleanupVerified', 'rawArtifacts'}
        if set(phase) != fields:
            raise ValueError('Incomplete telemetry')
        key = (phase['runId'], phase['profile'], phase['phase'])
        if key not in groups or key in seen:
            raise ValueError('Unexpected telemetry group')
        seen.add(key)
        for field in ('requestCount', 'elapsedSeconds', 'unexpectedErrors', 'dbPoolPeak',
                      'dbConnectionsPeak', 'queuePeak', 'heapPeakBytes', 'nonHeapPeakBytes',
                      'containerPeakBytes', 'cpuIntervalMs'):
            c.number(phase[field], 0)
        times = [timestamp(row['at']) for row in groups[key]]
        duration = (max(times) - min(times)).total_seconds()
        if (type(phase['requestCount']) is not int or type(phase['unexpectedErrors']) is not int or
                phase['requestCount'] < len(groups[key]) or
                phase['elapsedSeconds'] < c.read(CONFIG)['phases'][key[2]]['seconds'] * 0.9 or
                duration > phase['elapsedSeconds'] + 1 or phase['cpuIntervalMs'] <= 0 or
                phase['unexpectedErrors'] != 0 or phase['recoveryVerified'] is not True or
                phase['cleanupVerified'] is not True):
            raise ValueError('Unsuccessful or inconsistent telemetry')
        if not isinstance(phase['rawArtifacts'], list) or not phase['rawArtifacts']:
            raise ValueError('Raw telemetry references required')
        refs = set()
        for ref in phase['rawArtifacts']:
            if set(ref) != {'path', 'sha256'} or sha(regular_bytes(safe_file(root, ref['path']))) != ref['sha256']:
                raise ValueError('Raw telemetry hash mismatch')
            if ref['path'].casefold() in refs:
                raise ValueError('Duplicate telemetry reference')
            refs.add(ref['path'].casefold())
    if seen != set(groups):
        raise ValueError('Missing telemetry groups')
    return data


def throughput(telemetry):
    return [dict(runId=p['runId'], profile=p['profile'], phase=p['phase'],
                 requestsPerSecond=p['requestCount'] / p['elapsedSeconds']) for p in telemetry['phases']]


def replay(directory):
    payload = directory / 'payload'
    scan_payload(payload)
    rows = c.observations(payload / 'observations.jsonl')
    if len({row['runId'] for row in rows}) != c.read(CONFIG)['repetitions']:
        raise ValueError('Unexpected repetitions')
    summary = c.summarize(c.read(directory / 'environment.json'), c.read(CONFIG), rows, c.source_identity())
    if any(r['expectedStatusFailures'] for r in summary['results']):
        raise ValueError('Unexpected workload statuses')
    telemetry = telemetry_check(payload / 'telemetry.json', rows, payload / 'raw')
    c.write(directory / 'throughput.json', throughput(telemetry))
    pin = c.report(CONFIG, directory / 'environment.json', payload / 'observations.jsonl', directory / 'capacity')
    traces = c.read(payload / 'traces.json')
    if not isinstance(traces, list):
        raise ValueError('Trace list required')
    trace_dir = directory / 'traces'
    trace_dir.mkdir()
    refs = []
    for i, trace in enumerate(traces):
        path = trace_dir / f'trace-{i}.json'
        c.write(path, trace)
        refs.append(dict(path=path.name, sha256=c.digest(path)))
    c.write(trace_dir / 'index.json', dict(schemaVersion=1, capacityManifestSha256=pin, traces=refs))
    variants.validate(directory / 'capacity', pin, trace_dir / 'index.json')
    return pin


def run(_args):
    # No approved target-access isolation integration exists in this repository.
    # Do not invoke a collector or consume an authorization until one is reviewed.
    raise ValueError('Target execution is disabled pending an approved integration')


def verify(directory, pin, policy, policy_pin):
    if os.name != 'posix':
        raise ValueError('POSIX permissions required for private evidence verification')
    clean_source()
    directory = external(directory)
    files = tree_files(directory)
    # Validate and replay a private byte snapshot. Later changes to the
    # original directory cannot change the bytes being interpreted.
    with tempfile.TemporaryDirectory(prefix='od07-verify-') as tmp:
        snapshot = Path(tmp)
        for path in files:
            target = snapshot / path.relative_to(directory)
            target.parent.mkdir(parents=True, exist_ok=True)
            parent = target.parent
            while parent != snapshot:
                parent.chmod(0o700)
                parent = parent.parent
            target.write_bytes(regular_bytes(path))
            target.chmod(0o600)
        return verify_snapshot(snapshot, pin, policy, policy_pin)


def verify_snapshot(directory, pin, policy, policy_pin):
    files = tree_files(directory)
    names = {p.relative_to(directory).as_posix() for p in files}
    fixed = {'manifest.json', 'environment.json', 'preflight.json', 'status.json', 'throughput.json',
             'capacity/manifest.json', 'capacity/workloads.json', 'capacity/environment.json',
             'capacity/observations.jsonl', 'capacity/report.json', 'traces/index.json',
             'payload/observations.jsonl', 'payload/telemetry.json', 'payload/traces.json'}
    if not fixed <= names or any(n not in fixed and not re.fullmatch(
            r'(?:traces/trace-[0-9]+\.json|payload/raw/[A-Za-z0-9_-]+\.(?:json|jsonl|txt))', n)
            for n in names):
        raise ValueError('Unexpected or missing package file')
    for path in files:
        data = regular_bytes(path)
        data.decode('utf-8')
        if SECRET.search(data):
            raise ValueError('Potential secret in package')
    if sha(regular_bytes(directory / 'manifest.json')) != pin:
        raise ValueError('Manifest pin mismatch')
    manifest = c.read(directory / 'manifest.json')
    if set(manifest) != {'schemaVersion', 'scope', 'artifacts'} or manifest['scope'] != 'od07-collection-unverified' or manifest['schemaVersion'] != 1:
        raise ValueError('Invalid manifest')
    expected = set()
    for entry in manifest['artifacts']:
        if set(entry) != {'path', 'bytes', 'sha256'}:
            raise ValueError('Invalid inventory entry')
        path = directory / relative_name(entry['path'])
        data = regular_bytes(path)
        if (type(entry['bytes']) is not int or path in expected or
                len(data) != entry['bytes'] or sha(data) != entry['sha256']):
            raise ValueError('Artifact inventory mismatch')
        expected.add(path)
    if expected != set(files) - {directory / 'manifest.json'}:
        raise ValueError('Unexpected artifacts')
    scan_payload(directory / 'payload')
    status = c.read(directory / 'status.json')
    fields = {'state', 'startedUtc', 'endedUtc', 'sourceCommit', 'sourceIdentity', 'adapterSha256',
              'policySha256', 'executionClaim', 'authorizationRecord', 'capacityManifestSha256'}
    if (set(status) != fields or any(not isinstance(status[k], str) or
            not re.fullmatch('[0-9a-f]{64}', status[k]) for k in
            ('adapterSha256', 'policySha256', 'executionClaim', 'capacityManifestSha256'))):
        raise ValueError('Invalid status record')
    if (status['state'] != 'COMPLETE_UNAUTHENTICATED' or status['sourceCommit'] != commit() or
            status['sourceIdentity'] != c.source_identity() or status['policySha256'] != policy_pin):
        raise ValueError('Incomplete or different source or policy')
    meta, claim, _ = authorize(policy, policy_pin, status['authorizationRecord'], directory / 'environment.json',
                               status['adapterSha256'], timestamp(status['startedUtc']))
    if (claim != status['executionClaim'] or not timestamp(status['startedUtc']) <= timestamp(status['endedUtc']) < timestamp(meta['windowEnd'])):
        raise ValueError('Collection outside authorization')
    check_receipt(c.read(directory / 'preflight.json'), meta)
    payload, cap = directory / 'payload', directory / 'capacity'
    c.verify(cap, status['capacityManifestSha256'])
    if (c.read(cap / 'environment.json') != meta or
            c.digest(cap / 'observations.jsonl') != c.digest(payload / 'observations.jsonl')):
        raise ValueError('Capacity inputs differ')
    rows = c.observations(payload / 'observations.jsonl')
    if len({r['runId'] for r in rows}) != c.read(CONFIG)['repetitions']:
        raise ValueError('Unexpected repetitions')
    summary = c.summarize(meta, c.read(CONFIG), rows, c.source_identity())
    if any(r['expectedStatusFailures'] for r in summary['results']):
        raise ValueError('Unexpected statuses')
    telemetry = telemetry_check(payload / 'telemetry.json', rows, payload / 'raw')
    raw_names = {'payload/raw/' + ref['path'] for phase in telemetry['phases'] for ref in phase['rawArtifacts']}
    if raw_names != {n for n in names if n.startswith('payload/raw/')}:
        raise ValueError('Unreferenced raw artifact')
    if c.read(directory / 'throughput.json') != throughput(telemetry):
        raise ValueError('Throughput mismatch')
    if any(not timestamp(status['startedUtc']) <= timestamp(r['at']) <= timestamp(status['endedUtc']) for r in rows):
        raise ValueError('Observation outside collection interval')
    variants.validate(cap, status['capacityManifestSha256'], directory / 'traces/index.json')
    index = c.read(directory / 'traces/index.json')
    if ({'traces/' + ref['path'] for ref in index['traces']} !=
            {n for n in names if n.startswith('traces/') and n != 'traces/index.json'}):
        raise ValueError('Unreferenced trace artifact')
    if [variants.safe_trace(directory / 'traces', ref) for ref in index['traces']] != c.read(payload / 'traces.json'):
        raise ValueError('Trace replay mismatch')
    return dict(verified=True, authorityVerified=False, approvedLimits=False, releaseAuthorized=False)


class QuietParser(argparse.ArgumentParser):
    def error(self, message):
        self.exit(2, 'Invalid arguments. Use --help for usage.\n')


def main():
    # Reject before argument parsing, path construction, Git or input access.
    if len(sys.argv) > 1 and sys.argv[1] == 'run':
        print('Target execution is disabled.', file=sys.stderr)
        return 1
    parser = QuietParser()
    sub = parser.add_subparsers(dest='command', required=True)
    sub.add_parser('plan')
    sub.add_parser('run', help='disabled')
    v = sub.add_parser('verify')
    v.add_argument('directory', type=Path)
    v.add_argument('--sha256', required=True)
    v.add_argument('--policy', type=Path, required=True)
    v.add_argument('--policy-sha256', required=True)
    args = parser.parse_args()
    try:
        result = plan() if args.command == 'plan' else (run(args) if args.command == 'run' else verify(args.directory, args.sha256, args.policy, args.policy_sha256))
        print(json.dumps(result, indent=2))
    except (Exception, KeyboardInterrupt):
        print('Rejected or incomplete. Target execution is disabled pending approved integration.'
              if args.command == 'run' else 'Evidence verification rejected.', file=sys.stderr)
        return 1
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
