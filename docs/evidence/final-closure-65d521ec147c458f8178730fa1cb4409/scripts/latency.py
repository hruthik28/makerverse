"""Measure local servlet and PostgreSQL durations in an owned disposable stack."""
import argparse
from concurrent.futures import ThreadPoolExecutor
import http.client
import json
import math
from pathlib import Path
import re
import secrets
import subprocess
import sys
import time
import uuid

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/technical-evidence'))
from measure import owned_database, docker


def percentiles(values):
    ordered = sorted(values)
    return {f'p{p}': ordered[max(0, math.ceil(len(ordered)*p/100)-1)]
            for p in (50, 95, 99)} if ordered else {}


def main():
    parser = argparse.ArgumentParser()
    for key in ('project', 'context', 'output'):
        parser.add_argument('--' + key, required=True)
    a = parser.parse_args()
    db = owned_database(a.project, a.context)
    out = Path(a.output).resolve()
    if out.parent != (ROOT / 'docs/evidence').resolve() or not out.name.startswith('closure-local-'):
        raise ValueError('Unexpected output location')
    def sql(statement):
        return docker(a.context, 'exec', db, 'psql', '-X', '-U', 'postgres', '-d',
                      'makerverse', '-v', 'ON_ERROR_STOP=1', '-At', '-c', statement)
    app = docker(a.context, 'ps', '-q', '--filter', f'label=com.docker.compose.project={a.project}',
                 '--filter', 'label=com.docker.compose.service=app')
    def request(method, path, body=None, cookie='', token=''):
        headers = {'Origin': 'http://127.0.0.1:5173', 'Accept': 'application/json'}
        if cookie:
            headers.update({'Cookie': cookie, 'X-CSRF-TOKEN': token})
        if body is not None:
            headers['Content-Type'] = 'application/json'
        c = http.client.HTTPConnection('127.0.0.1', 8080, timeout=30)
        start = time.perf_counter()
        try:
            c.request(method, path, json.dumps(body) if body is not None else None, headers)
            r = c.getresponse()
            return r.status, r.read(), r.getheaders(), (time.perf_counter()-start)*1000
        finally:
            c.close()
    def required(r, allowed=(200,)):
        if r[0] not in allowed:
            raise RuntimeError('Setup HTTP status ' + str(r[0]))
        return json.loads(r[1])
    def cookies(r):
        return '; '.join(v.split(';', 1)[0] for k, v in r[2] if k.lower() == 'set-cookie')
    r = request('GET', '/api/v1/auth/csrf')
    token, cookie = required(r)['csrfToken'], cookies(r)
    email, password = 'closure-' + uuid.uuid4().hex + '@example.invalid', secrets.token_urlsafe(32)
    required(request('POST', '/api/v1/auth/registrations', dict(email=email, password=password),
                     cookie, token), (200, 202))
    sql(f"UPDATE app_user SET registration_status='ACTIVE',email_verified_at=now(),registration_expires_at=NULL WHERE email_normalized='{email}'")
    r = request('POST', '/api/v1/auth/login', dict(email=email, password=password), cookie, token)
    token, cookie = required(r)['csrfToken'], cookies(r)
    book = dict(bindingType='SADDLE_STITCH', printedPageCount=16, signatureCapacity=8,
                trimWidthMm='100', trimHeightMm='140', sheetWidthMm='200', sheetHeightMm='140',
                stockThicknessMm='0.10', margins=dict.fromkeys(('topMm','rightMm','bottomMm','leftMm'),'0'))
    def access():
        return docker(a.context, 'exec', app, 'cat', '/tmp/closure-access.log').splitlines()
    def durations():
        # Discard raw SQL immediately. Only numeric durations enter the report.
        p = subprocess.run(['docker', '--context', a.context, 'logs', db], capture_output=True,
                           text=True, timeout=30, check=True)
        return [float(n) for n in re.findall(r'duration: ([0-9.]+) ms', p.stdout + p.stderr)]
    results = []
    try:
        sql('ALTER ROLE makerverse_app SET log_parameter_max_length = 0')
        sql('ALTER ROLE makerverse_app SET log_min_duration_statement = 0')
        docker(a.context, 'restart', app)
        for _ in range(120):
            try:
                if request('GET', '/api/v1/health/ready')[0] == 200:
                    break
            except OSError:
                pass
            time.sleep(1)
        else:
            raise RuntimeError('Disposable application failed to restart')
        for name, method, path, body in (
            ('session', 'GET', '/api/v1/auth/session', None),
            ('book-calculation', 'POST', '/api/v1/book/calculations', book)):
            for concurrency in (1, 4):
                warm = request(method, path, body, cookie, token)
                if warm[0] != 200:
                    raise RuntimeError('Warmup HTTP status ' + str(warm[0]))
                before_access, before_db = access(), durations()
                with ThreadPoolExecutor(max_workers=concurrency) as pool:
                    samples = list(pool.map(lambda _: request(method, path, body, cookie, token), range(20)))
                after_access, after_db = access(), durations()
                if after_access[:len(before_access)] != before_access or after_db[:len(before_db)] != before_db:
                    raise RuntimeError('Timing log changed during probe')
                lines = after_access[len(before_access):]
                parsed = [re.fullmatch(r'(GET|POST) (\d{3}) (\d+)', line) for line in lines]
                if len(parsed) != len(samples) or any(not m for m in parsed):
                    raise RuntimeError('Servlet timing inventory mismatch')
                if any(s[0] != 200 for s in samples) or any(m[2] != '200' for m in parsed):
                    raise RuntimeError('Measured HTTP failure')
                db_ms = after_db[len(before_db):]
                if not db_ms:
                    raise RuntimeError('No database timings observed')
                server_ms = [int(m[3])/1000 for m in parsed]
                results.append(dict(workload=name, concurrency=concurrency, samples=len(samples),
                    clientMs=percentiles([s[3] for s in samples]), servletMs=percentiles(server_ms),
                    databaseStatementMs=percentiles(db_ms), databaseStatements=len(db_ms),
                    databaseTotalMs=sum(db_ms), servletTotalMs=sum(server_ms)))
    finally:
        sql('ALTER ROLE makerverse_app RESET log_min_duration_statement')
        sql('ALTER ROLE makerverse_app RESET log_parameter_max_length')
    result = dict(scope='disposable synthetic timing', results=results,
        limitations=['Servlet duration includes request handling and response writing.',
          'Database statement durations are aggregate observations for each phase, including background activity.',
          'Concurrent statement durations overlap. No per-request application-exclusive time is established.',
          'Logging adds overhead. These samples do not establish hosted capacity or target limits.'])
    with (out/'latency.json').open('x', encoding='utf-8') as f:
        json.dump(result, f, indent=2)
        f.write('\n')


if __name__ == '__main__':
    main()
