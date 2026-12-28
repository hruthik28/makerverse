"""Disposable-only authenticated workflow load probe. Never sends credentials to reports."""
import argparse
import concurrent.futures
import datetime
import hashlib
import io
import http.cookiejar
import json
import math
import os
import re
import secrets
import subprocess
import threading
import time
import urllib.error
import urllib.request
import uuid
import zipfile
from pathlib import Path
from load_resources import ResourceError, Sampler

APP = 'http://127.0.0.1:8080'
MAIL = 'http://127.0.0.1:8025'
USERS = 25
BOOK = dict(bindingType='SADDLE_STITCH', printedPageCount=16, signatureCapacity=8,
            trimWidthMm='100', trimHeightMm='140', sheetWidthMm='200', sheetHeightMm='140',
            margins=dict(topMm='0', rightMm='0', bottomMm='0', leftMm='0'))
BRICK = dict(configuration=dict(studio='BRICK', catalogueVersion=1,
    placements=[dict(placementId='3d0efba9-6c04-4460-90b7-a97d393c8c41', partCode='unit', color='red', x=0, y=0, z=0, rotationCode='0')],
    inventory=[]))
PAPER = dict(studio='PAPER', modelFamily='CUBE', dimensions=dict(unit='mm', parameters=dict(edge='50')))
PAPER_CALC = dict(**PAPER, sheet=dict(source='CUSTOM', unit='mm', width='210', height='297',
    orientation='PORTRAIT', margins=dict(unit='mm', top='10', right='10', bottom='10', left='10')), copies=1)


PAPER.update(PAPER_CALC)
PAPER['stock'] = dict(source='CUSTOM', category='PAPER', gsm='120', thickness=dict(value='0.15', unit='mm'))


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


class Failure(Exception):
    """Only bounded, non-sensitive labels may reach the report."""


class Pacer:
    """Share a loopback source fairly without bypassing server rate limits."""
    def __init__(self):
        self.lock = threading.Lock()
        self.next = {}
        self.exports = threading.BoundedSemaphore(2)

    def wait(self, scope):
        with self.lock:
            now = time.monotonic()
            slot = max(now, self.next.get(scope, now))
            self.next[scope] = slot + 2.1
        time.sleep(max(0, slot - now))


class Client:
    def __init__(self):
        self.token = None
        self.lock = threading.Lock()
        # The disposable application uses Secure cookies behind its local HTTP proxy.
        # This jar is restricted to the two hardcoded loopback origins; redirects are denied.
        policy = http.cookiejar.DefaultCookiePolicy(secure_protocols=('https', 'wss', 'http'))
        self.http = urllib.request.build_opener(urllib.request.ProxyHandler({}), NoRedirect(),
            urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar(policy)))

    def request(self, path, data=None, token=None, method=None, mail=False, deadline=False):
        if not path.startswith('/api/') or path.startswith('//'):
            raise Failure('invalid_path')
        headers = {'Accept': 'application/json'}
        if token:
            headers['X-CSRF-TOKEN'] = token
            headers['Origin'] = 'http://127.0.0.1:5173'
        if deadline:
            headers['Mutation-Not-After'] = (datetime.datetime.now(datetime.timezone.utc)
                + datetime.timedelta(seconds=60)).strftime('%Y-%m-%dT%H:%M:%S.%fZ')
        body = None
        if data is not None:
            body = json.dumps(data).encode()
            headers['Content-Type'] = 'application/json'
        req = urllib.request.Request((MAIL if mail else APP) + path, body, headers,
                                     method=method or ('POST' if body is not None else 'GET'))
        try:
            with self.lock:
                with self.http.open(req, timeout=30) as response:
                    return response.read()
        except urllib.error.HTTPError as error:
            raise Failure('http_' + str(error.code)) from None
        except (OSError, TimeoutError, urllib.error.URLError):
            raise Failure('network_or_timeout') from None

    def json(self, *args, **kwargs):
        try:
            return json.loads(self.request(*args, **kwargs))
        except (ValueError, UnicodeError):
            raise Failure('invalid_json') from None

    def csrf(self):
        if self.token is None:
            self.token = self.json('/api/v1/auth/csrf')['csrfToken']
        return self.token


def verification_token(client, email):
    deadline = time.monotonic() + 45
    while time.monotonic() < deadline:
        messages = client.json('/api/v1/messages?start=0&limit=100', mail=True).get('messages', [])
        for message in messages:
            if message.get('Subject') != 'Verify your MAKERVERSE account':
                continue
            if not any(x.get('Address', '').lower() == email for x in message.get('To', [])):
                continue
            ident = message.get('ID', '')
            if not re.fullmatch(r'[A-Za-z0-9_-]+', ident):
                raise Failure('invalid_mail_id')
            raw = client.request('/api/v1/message/' + ident + '/raw', mail=True)
            match = re.search(rb'https://mailpit-test\.makerverse\.invalid/#/verify-email\?token=([A-Za-z0-9_-]{43})', raw)
            if match:
                return match.group(1).decode()
        time.sleep(.25)
    raise Failure('verification_mail_timeout')


def setup_user():
    client = Client()
    email = 'load-' + uuid.uuid4().hex + '@example.invalid'
    password = secrets.token_urlsafe(32) + 'aA1!'
    client.json('/api/v1/auth/registrations', dict(email=email, password=password), client.csrf())
    token = verification_token(Client(), email)
    session = client.json('/api/v1/auth/registrations/verify', dict(token=token), client.csrf())
    if not session.get('user', {}).get('id'):
        raise Failure('session_missing')
    client.token = session['csrfToken']
    client.email = email
    client.user_id = session['user']['id']
    if not re.fullmatch(r'[0-9a-f-]{36}', client.user_id):
        raise Failure('invalid_user_id')
    return client


def workflow(client, other, index, phase, record, pacer=None):
    def operation(name, action):
        start = time.monotonic()
        try:
            scopes = {'share_grant': 'sharing-write', 'share_revoke': 'sharing-write',
                      'shared_workflow_create': 'workflow-write', 'shared_workflow_transition': 'workflow-write',
                      'shared_workflow_read': 'workflow-read', 'shared_workflow_verify': 'workflow-read',
                      'shared_assistance': 'assistance-write', 'revocation_isolation': 'assistance-read'}
            scope = scopes.get(name)
            if name.startswith('export_'):
                scope = 'book-export' if index % 2 == 0 else 'brick-export'
            if name == 'brick_calculate':
                scope = 'brick-calculation'
            if pacer and scope:
                pacer.wait(scope)
            if pacer and name.startswith('paper_export_'):
                with pacer.exports:
                    result = action()
            else:
                result = action()
        except (Failure, KeyError, TypeError, ValueError) as error:
            record.append((phase, name, time.monotonic() - start, False,
                           str(error) if isinstance(error, Failure) else 'invalid_response', start))
            raise Failure('workflow_failed') from None
        record.append((phase, name, time.monotonic() - start, True, None, start))
        return result

    def post(path, body, deadline=False):
        return client.json(path, body, client.csrf(), deadline=deadline)

    def require(condition, reason):
        if not condition:
            raise Failure(reason)

    def reopen(path, project, revision):
        result = client.json(path)
        require(result.get('projectId') == project and result.get('revisionId') == revision,
                'revision_identity_mismatch')
        return result

    # Each user creates and reopens a real saved revision and checks exported bytes.
    if index % 2 == 0:
        operation('book_calculate', lambda: post('/api/v1/book/calculations', BOOK))
        saved = operation('book_save', lambda: post('/api/v1/book/saved-configurations',
            dict(operationId=str(uuid.uuid4()), configuration=BOOK), deadline=True))
        project, revision = saved['projectId'], saved['revisionId']
        operation('book_reopen', lambda: reopen(f'/api/v1/book/saved-configurations/{project}/revisions/1', project, revision))
    else:
        operation('brick_calculate', lambda: post('/api/v1/brick/calculations', BRICK))
        saved = operation('brick_save', lambda: post('/api/v1/brick/saved-configurations', BRICK))
        project, revision = saved['projectId'], saved['revisionId']
        operation('brick_reopen', lambda: reopen(f'/api/v1/brick/saved-configurations/{project}/revisions/1', project, revision))
    if not re.fullmatch(r'[0-9a-f-]{36}', project) or not re.fullmatch(r'[0-9a-f-]{36}', revision):
        raise Failure('invalid_project_id')
    for fmt in (('PDF', 'SVG') if index % 2 == 0 else ('PDF', 'CSV')):
        def export():
            content = client.request(f'/api/v1/projects/{project}/exports',
                dict(revisionId=revision, format=fmt), client.csrf())
            if not content or (fmt == 'PDF' and not content.startswith(b'%PDF')) or (
                    fmt == 'SVG' and not content.startswith(b'PK')):
                raise Failure('invalid_export')
            if fmt == 'SVG':
                try:
                    with zipfile.ZipFile(io.BytesIO(content)) as archive:
                        require(any(name.endswith('.svg') for name in archive.namelist()), 'invalid_svg_zip')
                        require(archive.testzip() is None, 'invalid_svg_zip')
                except zipfile.BadZipFile:
                    raise Failure('invalid_svg_zip') from None
            if fmt == 'CSV':
                require(b',' in content and b'\n' in content, 'invalid_csv')
            return content
        operation('export_' + fmt.lower(), export)

    operation('paper_calculate', lambda: post('/api/v1/paper/calculations', PAPER_CALC))
    shell = operation('paper_create', lambda: post('/api/v1/projects',
        dict(operationId=str(uuid.uuid4()), name='Load probe', studio='PAPER'), deadline=True))
    paper_id = shell['project']['projectId']
    if not re.fullmatch(r'[0-9a-f-]{36}', paper_id):
        raise Failure('invalid_project_id')
    def save_paper():
        return client.json(f'/api/v1/projects/{paper_id}/configuration',
            dict(requestId=str(uuid.uuid4()), expectedVersion=1, studioSchemaVersion=1,
                 derivationVersion='PAPER-GEOMETRY-NET-1', configuration=PAPER),
            client.csrf(), method='PUT', deadline=True)
    saved_paper = operation('paper_save', save_paper)
    paper_revision = saved_paper['revision']['revisionId']
    if not re.fullmatch(r'[0-9a-f-]{36}', paper_revision):
        raise Failure('invalid_revision_id')
    for fmt in ('PDF', 'SVG'):
        def paper_export():
            data = client.request(f'/api/v1/paper/projects/{paper_id}/exports',
                dict(revisionId=paper_revision, format=fmt), client.csrf())
            if not data.startswith(b'%PDF' if fmt == 'PDF' else b'PK'):
                raise Failure('invalid_export')
        operation('paper_export_' + fmt.lower(), paper_export)

    sharing = f'/api/v1/projects/{project}/sharing'
    operation('share_grant', lambda: post(sharing, dict(email=other.email, role='EDITOR')))
    try:
        operation('shared_assistance', lambda: other.json(f'/api/v1/projects/{project}/assistance',
            dict(operationId=str(uuid.uuid4()), message='Disposable acceptance probe'), other.csrf()))
        title = 'Load probe ' + uuid.uuid4().hex
        workflow_path = f'/api/v1/projects/{project}/workflow'
        operation('shared_workflow_create', lambda: other.json(workflow_path,
            dict(operationId=str(uuid.uuid4()), title=title), other.csrf()))
        def read_workflow():
            matches = [item for item in other.json(workflow_path)['items'] if item['title'] == title]
            require(len(matches) == 1, 'workflow_identity_mismatch')
            return matches[0]
        item = operation('shared_workflow_read', read_workflow)
        item_id = item['id']
        if not re.fullmatch(r'[0-9a-f-]{36}', item_id):
            raise Failure('invalid_workflow_id')
        operation('shared_workflow_transition', lambda: other.json(
            f'/api/v1/projects/{project}/workflow/{item_id}', dict(state='IN_PROGRESS', version=item['version']),
            other.csrf(), method='PATCH'))
        operation('shared_workflow_verify', lambda: require(read_workflow()['state'] == 'IN_PROGRESS',
                  'workflow_transition_mismatch'))
    finally:
        operation('share_revoke', lambda: client.request(sharing + '/' + other.user_id,
            token=client.csrf(), method='DELETE'))
    def isolation():
        try:
            other.json(f'/api/v1/projects/{project}/assistance')
        except Failure as error:
            if str(error) in ('http_403', 'http_404'):
                return
            raise
        raise Failure('revocation_not_enforced')
    operation('revocation_isolation', isolation)


def percentile(values, p):
    """Nearest-rank percentile; empty samples have no percentile."""
    return sorted(values)[max(0, math.ceil(len(values) * p) - 1)] if values else None


def summarize(records, elapsed):
    grouped = {}
    for phase, name, duration, ok, error, _ in records:
        grouped.setdefault((phase, name), []).append((duration * 1000, ok, error))
    rows = []
    for (phase, name), values in sorted(grouped.items()):
        times = [v[0] for v in values]
        failures = [v[2] for v in values if not v[1]]
        rows.append(dict(phase=phase, operation=name, attempts=len(values), passed=len(values)-len(failures),
            failed=len(failures), timeoutOrNetworkErrors=failures.count('network_or_timeout'),
            p50Ms=percentile(times, .5), p95Ms=percentile(times, .95), p99Ms=percentile(times, .99),
            errors={key: failures.count(key) for key in sorted(set(failures))}))
    phases = {}
    for phase in sorted({r[0] for r in records}):
        samples = [r for r in records if r[0] == phase]
        span = max(r[5] + r[2] for r in samples) - min(r[5] for r in samples)
        phases[phase] = dict(elapsedSeconds=span, passed=sum(r[3] for r in samples),
                             failed=sum(not r[3] for r in samples),
                             completedOperationsPerSecond=sum(r[3] for r in samples)/span if span > 0 else 0)
    origin = min((r[5] for r in records), default=0)
    raw = [dict(phase=p, operation=n, durationMs=d*1000, passed=ok, error=e,
                startOffsetSeconds=t-origin) for p, n, d, ok, e, t in records]
    return dict(elapsedSeconds=elapsed, completedOperationsPerSecond=sum(r['passed'] for r in rows)/elapsed
                if elapsed > 0 else 0, phases=phases, operations=rows, raw=raw)


def source_snapshot():
    root = Path(__file__).resolve().parents[2]
    def git(*args):
        return subprocess.check_output(['git', *args], cwd=root)
    commit = git('rev-parse', 'HEAD').decode().strip()
    names = git('ls-files', '-z', '--cached', '--others', '--exclude-standard', '--',
                'backend/src', 'frontend/src', 'frontend/tests', 'ops/acceptance',
                'backend/pom.xml', 'frontend/package-lock.json', 'frontend/package.json',
                'compose.yaml', 'Dockerfile').decode().split('\0')
    digest = hashlib.sha256()
    for name in sorted(set(filter(None, names))):
        path = root / name
        content = path.read_bytes() if path.is_file() else b'<deleted>'
        digest.update(name.encode() + b'\0' + hashlib.sha256(content).digest())
    return dict(commit=commit, treeSha256=digest.hexdigest(),
                harnessSha256=hashlib.sha256(Path(__file__).read_bytes()).hexdigest())


def run(duration):
    if not re.fullmatch(r'makerverse-e2e-[0-9a-f]{32}', os.environ.get('MAKERVERSE_E2E_PROJECT', '')):
        raise Failure('disposable_project_required')
    try:
        sampler = Sampler(os.environ['MAKERVERSE_E2E_PROJECT'])
    except ResourceError:
        raise Failure('verified_disposable_containers_required') from None
    # Provision isolated test accounts sequentially to respect the authentication pacer.
    before = source_snapshot()
    users = []
    for i in range(USERS):
        users.append(setup_user())
        if i + 1 < USERS:
            time.sleep(2.1)
    records = [[] for _ in users]
    retries = [[] for _ in users]
    barrier = threading.Barrier(USERS)
    pacer = Pacer()
    def active(i):
        barrier.wait(timeout=60)
        try:
            workflow(users[i], users[(i + 1) % USERS], i, 'burst', records[i], pacer)
            until = time.monotonic() + duration
            while time.monotonic() < until:
                # Continue authenticated studio activity without repeatedly creating
                # projects or exhausting write limits for the same account.
                start = time.monotonic()
                if i % 2:
                    # The default identity budget is six calculations per minute.
                    # Leave room for the initial calculation and retry attempts.
                    time.sleep(12)
                    pacer.wait('brick-calculation')
                for attempt in range(4):
                    try:
                        users[i].json('/api/v1/brick/calculations' if i % 2 else '/api/v1/book/calculations',
                                      BRICK if i % 2 else BOOK, users[i].csrf())
                        break
                    except Failure as error:
                        retries[i].append(str(error))
                        if attempt == 3 or str(error) not in ('http_429', 'http_503', 'network_or_timeout'):
                            raise
                        time.sleep(2 ** attempt)
                records[i].append(('sustained', 'studio_calculate', time.monotonic()-start, True, None, start))
                time.sleep(.5)
        except (Failure, KeyError, TypeError, ValueError) as error:
            records[i].append(('failure', 'user_workflow', 0, False,
                               str(error) if isinstance(error, Failure) else 'invalid_response', time.monotonic()))
            return False
        return True
    cpu_start = time.process_time()
    start = time.monotonic()
    sampler.start()
    try:
        with concurrent.futures.ThreadPoolExecutor(max_workers=USERS) as pool:
            outcomes = list(pool.map(active, range(USERS)))
        elapsed = time.monotonic() - start
        recovery_start = time.monotonic()
        recovery_ok = True
        try:
            users[0].json('/api/v1/auth/session')
            users[0].json('/api/v1/projects')
        except Failure:
            recovery_ok = False
        recovery_seconds = time.monotonic() - recovery_start
    finally:
        sampler.stop()
    resources = sampler.report()
    after = source_snapshot()
    return dict(schemaVersion=1, scope='PASS_LOCAL' if all(outcomes) and recovery_ok and before == after
                and resources['scope'] == 'PASS_LOCAL' else 'FAILED_LOCAL',
        sourceBefore=before, sourceAfter=after,
        target='disposable-loopback', concurrentUsers=USERS, requestedSustainedSeconds=duration,
        completedUsers=sum(outcomes), clientCpuSeconds=time.process_time()-cpu_start,
        resources=resources,
        recovery=dict(passed=recovery_ok, elapsedSeconds=recovery_seconds),
        readRetryErrors=[error for group in retries for error in group],
        measurements=summarize([r for group in records for r in group], elapsed))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--confirm-disposable', action='store_true', required=True)
    parser.add_argument('--duration', type=int, default=30)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    if not 1 <= args.duration <= 600:
        parser.error('duration must be between 1 and 600 seconds')
    try:
        result = run(args.duration)
    except Failure as error:
        result = dict(schemaVersion=1, scope='FAILED_LOCAL', reason=str(error))
    except (KeyError, TypeError, ValueError):
        result = dict(schemaVersion=1, scope='FAILED_LOCAL', reason='disposable_setup_failed')
    # Never overwrite evidence or include tokens, cookies, identifiers, or response bodies.
    with args.output.open('x', encoding='utf-8') as out:
        json.dump(result, out, indent=2)
        out.write('\n')
    return 0 if result['scope'] == 'PASS_LOCAL' else 1


if __name__ == '__main__':
    raise SystemExit(main())
