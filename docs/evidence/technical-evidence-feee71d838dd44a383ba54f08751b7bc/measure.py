"""Local-only HTTP, PostgreSQL and real BrickPreview measurements. No credentials in output."""
import argparse
from concurrent.futures import ThreadPoolExecutor
import datetime as dt
import http.client
import json
import math
import os
from pathlib import Path
import secrets
import subprocess
import time
import uuid

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent
ORIGIN = 'http://127.0.0.1:5173'


def quantiles(values):
    values = sorted(values)
    return {f'p{p}': values[max(0, math.ceil(len(values)*p/100)-1)] for p in (50, 95, 99)} if values else {}


def docker(context, *args):
    return subprocess.run(['docker', '--context', context, *args], capture_output=True,
                          text=True, timeout=90, check=True).stdout.strip()


def owned_database(project, context):
    import re
    if (not re.fullmatch(r'makerverse-e2e-[0-9a-f]{32}', project) or
        os.environ.get('MAKERVERSE_E2E_PROJECT') != project or
        os.environ.get('MAKERVERSE_TEST_DISPOSABLE_DATABASES') != 'true'):
        raise ValueError('Disposable runner identity required')
    endpoint = json.loads(docker(context, 'context', 'inspect', context))[0]['Endpoints']['docker']['Host']
    if context not in ('desktop-linux', 'default') or not endpoint.startswith(('npipe:////./pipe/docker', 'unix:///var/run/docker.sock')):
        raise ValueError('Local Docker endpoint required')
    ids = docker(context, 'ps', '-q', '--filter', f'label=com.docker.compose.project={project}',
                 '--filter', 'label=com.docker.compose.service=database').splitlines()
    if len(ids) != 1 or not re.fullmatch(r'[0-9a-f]{12,64}', ids[0]):
        raise ValueError('Unique disposable database unavailable')
    labels = json.loads(docker(context, 'inspect', '--format', '{{json .Config.Labels}}', ids[0]))
    if labels.get('com.docker.compose.project') != project:
        raise ValueError('Database ownership mismatch')
    app = docker(context, 'ps', '-q', '--filter', f'label=com.docker.compose.project={project}',
                 '--filter', 'label=com.docker.compose.service=app')
    if docker(context, 'port', app, '8080/tcp') != '127.0.0.1:8080':
        raise ValueError('Unexpected application binding')
    return ids[0]


def main():
    parser = argparse.ArgumentParser()
    for key in ('project', 'context', 'output'):
        parser.add_argument('--' + key, required=True)
    args = parser.parse_args()
    db = owned_database(args.project, args.context)
    output = Path(args.output).resolve()
    if output.parent != (ROOT / 'docs/evidence').resolve() or not output.name.startswith('technical-local-'):
        raise ValueError('Unexpected output directory')

    def sql(statement):
        return docker(args.context, 'exec', db, 'psql', '-X', '-U', 'postgres', '-d', 'makerverse',
                      '-v', 'ON_ERROR_STOP=1', '-At', '-c', statement)

    cookie, token = '', ''
    def request(method, path, body=None, auth=True, deadline=None, accept='*/*'):
        headers = {'Origin': ORIGIN, 'Accept': accept}
        if auth:
            headers.update({'Cookie': cookie, 'X-CSRF-TOKEN': token})
        if deadline:
            headers['Mutation-Not-After'] = deadline
        if body is not None:
            headers['Content-Type'] = 'application/json'
        conn = http.client.HTTPConnection('127.0.0.1', 8080, timeout=45)
        start = time.perf_counter()
        try:
            conn.request(method, path, json.dumps(body) if body is not None else None, headers)
            response = conn.getresponse()
            data = response.read()
            return response.status, data, response.getheaders(), (time.perf_counter()-start)*1000
        finally:
            conn.close()

    def required(result, statuses=(200,)):
        if result[0] not in statuses:
            raise RuntimeError(f'HTTP setup failed with status {result[0]}')
        return json.loads(result[1])

    def cookies(headers):
        return '; '.join(v.split(';', 1)[0] for k, v in headers if k.lower() == 'set-cookie')

    email = 'technical-' + uuid.uuid4().hex + '@example.invalid'
    password = secrets.token_urlsafe(32)
    bootstrap = request('GET', '/api/v1/auth/csrf', auth=False)
    token = required(bootstrap)['csrfToken']
    cookie = cookies(bootstrap[2])
    required(request('POST', '/api/v1/auth/registrations', {'email': email, 'password': password}), (200, 202))
    # Activate only this synthetic account in the uniquely owned disposable database.
    sql(f"UPDATE app_user SET registration_status='ACTIVE',email_verified_at=now(),registration_expires_at=NULL WHERE email_normalized='{email}'")
    login = request('POST', '/api/v1/auth/login', {'email': email, 'password': password})
    token = required(login)['csrfToken']
    cookie = cookies(login[2])
    owner = sql(f"SELECT id FROM app_user WHERE email_normalized='{email}'")
    uuid.UUID(owner)
    # Provision the disposable clock only for mutation receipt tests.
    lineage = str(uuid.UUID(os.environ['MAKERVERSE_CURSOR_CLOCK_LINEAGE_ID']))
    epoch = str(uuid.UUID(os.environ['MAKERVERSE_CURSOR_CLOCK_AUTHORITY_EPOCH']))
    if sql(f"SELECT count(*) FROM database_clock_watermark WHERE singleton AND lifecycle_state='ACTIVE' "
           f"AND lineage_id='{lineage}'::uuid AND authority_epoch='{epoch}'::uuid") != '1':
        raise RuntimeError('Disposable clock provisioner did not establish the expected fence')
    deadline = (dt.datetime.now(dt.timezone.utc)+dt.timedelta(seconds=120)).isoformat(timespec='microseconds').replace('+00:00','Z')
    book = dict(bindingType='SADDLE_STITCH', printedPageCount=16, signatureCapacity=8,
                trimWidthMm='100', trimHeightMm='140', sheetWidthMm='200', sheetHeightMm='140',
                stockThicknessMm='0.10', margins=dict.fromkeys(('topMm','rightMm','bottomMm','leftMm'),'0'))
    config = dict(studio='BRICK', catalogueVersion=1, placements=[dict(placementId=str(uuid.uuid4()), partCode='unit',
                  color='red', x=0,y=0,z=0,rotationCode='0')], inventory=[])
    saved = required(request('POST','/api/v1/book/saved-configurations',
                             dict(operationId=str(uuid.uuid4()), configuration=book), deadline=deadline), (201,))
    brick = required(request('POST','/api/v1/brick/saved-configurations',dict(configuration=config)), (201,))
    negotiation = request('POST','/api/v1/brick/calculations/csv',dict(configuration=config), accept='application/json')
    negotiation_result = dict(status=negotiation[0], responseBytes=len(negotiation[1]))
    if negotiation[0] != 406: raise RuntimeError(f'Incompatible Accept returned {negotiation[0]}')
    sql(f"INSERT INTO project(id,owner_user_id,studio_type,name,created_at,updated_at,current_version,metadata_version) "
        f"SELECT gen_random_uuid(),'{owner}'::uuid,'BOOK','Synthetic '||g,now(),now(),0,1 FROM generate_series(1,5000) g")
    sql('ANALYZE project; ANALYZE project_revision')
    cases = [
        ('session', 'GET', '/api/v1/auth/session', None, 30, 4),
        ('project-list', 'GET', '/api/v1/projects?sort=updatedAt&direction=desc&limit=20', None, 4, 2),
        ('project-detail', 'GET', '/api/v1/projects/'+saved['projectId'], None, 4, 2),
        ('book-calculation', 'POST', '/api/v1/book/calculations', book, 3, 1),
        ('brick-calculation', 'POST', '/api/v1/brick/calculations', dict(configuration=config), 3, 1),
        ('book-revision', 'GET', '/api/v1/book/saved-configurations/'+saved['projectId']+'/revisions/1', None, 3, 1),
        ('brick-revision', 'GET', '/api/v1/brick/saved-configurations/'+brick['projectId']+'/revisions/1', None, 3, 1),
        ('book-pdf', 'POST', '/api/v1/projects/'+saved['projectId']+'/exports', dict(revisionId=saved['revisionId'],format='PDF'), 2, 1),
        ('book-svg', 'POST', '/api/v1/projects/'+saved['projectId']+'/exports', dict(revisionId=saved['revisionId'],format='SVG'), 2, 1),
        ('brick-csv', 'POST', '/api/v1/brick/calculations/csv', dict(configuration=config), 1, 1),
        ('brick-pdf', 'POST', '/api/v1/brick/calculations/pdf', dict(configuration=config), 1, 1),
    ]
    results = []
    for name, method, path, body, count, concurrency in cases:
        warm = request(method, path, body)
        if warm[0] != 200:
            results.append(dict(name=name, warmupStatus=warm[0], skipped=True))
            continue
        start = time.perf_counter()
        with ThreadPoolExecutor(max_workers=concurrency) as pool:
            samples = list(pool.map(lambda _: request(method, path, body), range(count)))
        duration = time.perf_counter()-start
        results.append(dict(name=name, concurrency=concurrency, warmup=1, samples=count,
            durationSeconds=duration, throughputPerSecond=count/duration,
            errorRate=sum(r[0] != 200 for r in samples)/count, statuses=[r[0] for r in samples],
            latencyMs=quantiles([r[3] for r in samples]), responseBytes=[len(r[1]) for r in samples]))

    bad = dict(config, placements=[dict(config['placements'][0], rotationCode='45')])
    invalid = request('POST','/api/v1/brick/calculations',dict(configuration=bad))
    oversized = dict(config, placements=[dict(config['placements'][0], placementId=str(uuid.uuid4())) for _ in range(2001)])
    large = request('POST','/api/v1/brick/calculations',dict(configuration=oversized))
    if invalid[0] != 400 or large[0] != 400:
        raise RuntimeError(f'Invalid input responses {invalid[0]}, {large[0]}')
    rejection = dict(invalidStatus=invalid[0], invalidMs=invalid[3], oversizedStatus=large[0],
                     oversizedMs=large[3], oversizedPlacements=2001, oversizedBytes=len(json.dumps(dict(configuration=oversized)).encode()))

    saves = []
    for version in range(1, 4):
        response = request('POST', '/api/v1/book/saved-configurations/'+saved['projectId']+'/revisions',
            dict(requestId=str(uuid.uuid4()), expectedVersion=version, configuration=book), deadline=deadline)
        required(response)
        saves.append(response[3])
    conflict = request('POST', '/api/v1/book/saved-configurations/'+saved['projectId']+'/revisions',
        dict(requestId=str(uuid.uuid4()), expectedVersion=1, configuration=book), deadline=deadline)
    if conflict[0] != 409: raise RuntimeError(f'Stale revision returned {conflict[0]}')
    persistence = dict(saveSamplesMs=saves, latencyMs=quantiles(saves), staleSaveStatus=conflict[0])

    # Synthetic owner-scoped project shells provide a nontrivial query-plan population.
    base = ("SELECT p.id,p.studio_type,p.name,p.created_at,p.updated_at,p.current_version,r.id AS current_revision_id "
            "FROM public.project p LEFT JOIN public.project_revision r ON r.project_id=p.id "
            "AND r.owner_user_id=p.owner_user_id AND r.version=p.current_version "
            f"WHERE p.owner_user_id='{owner}'::uuid AND (p.current_version=0 OR r.id IS NOT NULL) ")
    plans = {}
    for sort in ('updated_at','created_at','name COLLATE "C"'):
        plan = sql('EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) '+base+f'ORDER BY p.{sort} DESC,p.id DESC LIMIT 20')
        plans[sort] = json.loads(plan)
    activity = json.loads(sql("SELECT coalesce(json_agg(s),'[]'::json) FROM (SELECT state,wait_event_type,count(*) AS connections,"
                              "max(extract(epoch from (clock_timestamp()-xact_start))*1000) AS max_transaction_age_ms "
                              "FROM pg_stat_activity WHERE datname=current_database() GROUP BY state,wait_event_type) s"))
    indexes = json.loads(sql("SELECT coalesce(json_agg(s),'[]'::json) FROM (SELECT relname,indexrelname,idx_scan,idx_tup_read "
                             "FROM pg_stat_user_indexes WHERE relname IN ('project','project_revision') ORDER BY relname,indexrelname) s"))
    app = docker(args.context, 'ps', '-q', '--filter', f'label=com.docker.compose.project={args.project}',
                 '--filter', 'label=com.docker.compose.service=app')
    def wait_ready():
        start = time.monotonic()
        while time.monotonic()-start < 120:
            try:
                if request('GET','/api/v1/health/ready',auth=False)[0] == 200:
                    return (time.monotonic()-start)*1000
            except OSError: pass
            time.sleep(1)
        raise RuntimeError('Readiness recovery timed out')
    before = sql(f"SELECT current_version FROM project WHERE id='{saved['projectId']}'::uuid")
    docker(args.context, 'stop', db)
    try:
        ready_down = request('GET','/api/v1/health/ready',auth=False)[0]
        if ready_down != 503: raise RuntimeError(f'Database interruption readiness returned {ready_down}')
    finally:
        docker(args.context, 'start', db)
    db_recovery = wait_ready()
    docker(args.context, 'restart', app)
    app_recovery = wait_ready()
    reopened = request('GET','/api/v1/book/saved-configurations/'+saved['projectId']+'/revisions/4')
    recovered = required(reopened)
    after = sql(f"SELECT current_version FROM project WHERE id='{saved['projectId']}'::uuid")
    if before != '4' or after != before or recovered['revisionVersion'] != 4:
        raise RuntimeError('Persisted revision changed during recovery')
    reliability = dict(databaseDownReadiness=ready_down, databaseRecoveryMs=db_recovery,
                       applicationRecoveryMs=app_recovery, revisionBefore=int(before), revisionAfter=int(after),
                       authenticatedReopenStatus=reopened[0])
    result = dict(schemaVersion=1, scope='local-disposable', measuredAt=dt.datetime.now(dt.timezone.utc).isoformat(),
                  api=results, authenticationSetup=dict(csrfMs=bootstrap[3], loginMs=login[3], samples=1),
                  negotiation=negotiation_result, rejection=rejection, persistence=persistence, reliability=reliability,
                  database=dict(syntheticShells=5000, plans=plans, activitySnapshot=activity, indexes=indexes),
                  limitations=['HTTP includes connection, application and database time. No server trace separates them.',
                               'Small studio samples preserve rate limits. Percentiles are descriptive only.',
                               'Database activity is a snapshot, not pool utilization or transaction instrumentation.'])
    (output/'http-db.json').write_text(json.dumps(result, indent=2)+'\n', encoding='utf-8')
    measure_scene(output)


def measure_scene(output):
    frontend = ROOT/'frontend'
    html, tsx = frontend/'technical-scene.html', frontend/'technical-scene.tsx'
    if html.exists() or tsx.exists():
        raise ValueError('Temporary scene harness path already exists')
    server = None
    try:
        html.write_text('<div id="root"></div><script type="module" src="/technical-scene.tsx"></script>', encoding='utf-8')
        tsx.write_text((HERE/'scene.tsx').read_text(encoding='utf-8'), encoding='utf-8')
        env = os.environ.copy()
        env['MAKERVERSE_API_TARGET'] = 'http://127.0.0.1:8080'
        with (output/'vite.log').open('w', encoding='utf-8') as log:
            server = subprocess.Popen(['node','node_modules/vite/bin/vite.js','--host','127.0.0.1','--port','5199','--strictPort'],
                                      cwd=frontend, env=env, stdout=log, stderr=subprocess.STDOUT)
            for _ in range(60):
                if server.poll() is not None:
                    raise RuntimeError('Vite failed to start')
                try:
                    conn = http.client.HTTPConnection('127.0.0.1',5199,timeout=1)
                    conn.request('GET','/technical-scene.html')
                    response = conn.getresponse(); response.read(); conn.close()
                    if response.status == 200: break
                except OSError:
                    time.sleep(.5)
            else:
                raise RuntimeError('Vite readiness timed out')
            scene = subprocess.run(['node',str(HERE/'scene.cjs')], cwd=frontend, capture_output=True, text=True, timeout=180)
            if scene.returncode:
                raise RuntimeError('Browser measurement failed: '+scene.stderr[:500])
            (output/'scene.json').write_text(json.dumps(json.loads(scene.stdout), indent=2)+'\n', encoding='utf-8')
    finally:
        if server and server.poll() is None:
            server.terminate()
            try: server.wait(timeout=10)
            except subprocess.TimeoutExpired:
                server.kill(); server.wait()
        html.unlink(missing_ok=True)
        tsx.unlink(missing_ok=True)


if __name__ == '__main__':
    main()
