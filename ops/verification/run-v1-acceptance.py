"""Run V1 checks sequentially and bind results to the exact working source."""
import argparse
import datetime as dt
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
PREFIXES = ('backend/src/', 'frontend/src/', 'frontend/tests/', 'frontend/unit-tests/', 'frontend/scripts/',
            'ops/', '.github/workflows/')
FILES = {'Dockerfile', 'compose.yaml', '.dockerignore', 'backend/pom.xml',
         'frontend/.dockerignore',
         'frontend/package.json', 'frontend/package-lock.json', 'frontend/vite.config.ts',
         'frontend/playwright.config.ts', 'frontend/tsconfig.json',
         'frontend/tsconfig.app.json', 'frontend/tsconfig.node.json'}


def digest(data):
    return hashlib.sha256(data).hexdigest()


def identity():
    raw = subprocess.check_output(['git', 'ls-files', '-z', '--cached', '--others',
                                   '--exclude-standard'], cwd=ROOT)
    names = sorted(set(raw.decode('utf-8').split('\0')) - {''})
    lines = []
    for name in names:
        if name in FILES or name.startswith(PREFIXES):
            path = ROOT / name
            lines.append(name + ' ' + (digest(path.read_bytes()) if path.is_file() else 'DELETED'))
    return 'v1-source-sha256:' + digest(('\n'.join(lines) + '\n').encode())


def counts(text):
    result = {}
    patterns = {
        'maven': r'\[INFO\] Tests run: (\d+), Failures: (\d+), Errors: (\d+), Skipped: (\d+)',
        'unittest': r'Ran (\d+) tests? in',
        'playwright': r'(\d+) passed \([\d.]+(?:ms|s|m)(?: [\d.]+s)?\)',
        'vitest': r'Tests\s+(\d+) passed',
    }
    for name, pattern in patterns.items():
        matches = re.findall(pattern, text)
        if matches:
            result[name] = matches[-1]
    return result


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--output', type=Path, required=True)
    p.add_argument('--full', action='store_true')
    args = p.parse_args()
    out = args.output.resolve()
    if not out.is_relative_to(ROOT / '.local') or out.exists():
        p.error('Use a new directory under .local')
    out.mkdir(parents=True)
    npm = 'npm.cmd' if os.name == 'nt' else 'npm'
    commands = [
        ('readiness', [sys.executable, '-B', '-m', 'unittest', 'discover', '-s', 'ops/readiness', '-p', 'test_*.py']),
        ('ci', [sys.executable, '-B', '-m', 'unittest', 'discover', '-s', 'ops/ci', '-p', 'test_*.py']),
        ('capacity', [sys.executable, '-B', '-m', 'unittest', 'discover', '-s', 'ops/acceptance', '-p', 'test_*.py']),
        ('frontend-unit', [npm, '--prefix', 'frontend', 'run', 'test:unit']),
        ('frontend-build', [npm, '--prefix', 'frontend', 'run', 'build']),
        ('frontend-dependency-audit', [npm, '--prefix', 'frontend', 'audit', '--audit-level=high']),
    ]
    if args.full:
        commands.append(('disposable-regression', ['pwsh', '-NoProfile', '-File',
            'frontend/scripts/test-e2e.ps1', '-OperationalProbes', '-LoadProbeOutput',
            str(out / 'load-25.json')]))
    before = identity()
    results = []
    for name, command in commands:
        path = out / (name + '.log')
        start = dt.datetime.now(dt.timezone.utc).isoformat()
        with path.open('wb') as log:
            try:
                code = subprocess.run(command, cwd=ROOT, stdout=log, stderr=subprocess.STDOUT).returncode
            except OSError:
                code = 127
        data = path.read_bytes()
        results.append(dict(name=name, command=command, exitCode=code, startUtc=start,
            endUtc=dt.datetime.now(dt.timezone.utc).isoformat(), logSha256=digest(data),
            counts=counts(data.decode('utf-8-sig', errors='replace'))))
        if code:
            break
    after = identity()
    report = dict(schemaVersion=1, sourceBefore=before, sourceAfter=after,
        head=subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=ROOT, text=True).strip(),
        checks=results, complete=before == after and len(results) == len(commands)
        and all(r['exitCode'] == 0 for r in results))
    (out / 'run.json').write_text(json.dumps(report, indent=2) + '\n', encoding='utf-8')
    print('PASS_LOCAL' if report['complete'] else 'FAILED')
    return 0 if report['complete'] else 1


if __name__ == '__main__':
    raise SystemExit(main())
