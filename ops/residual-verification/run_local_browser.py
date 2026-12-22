"""Run existing prototype accessibility and visual tests in a disposable checkout."""
import argparse
import datetime as dt
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/readiness'))
from evaluate import source_identity


def now():
    return dt.datetime.now(dt.timezone.utc).isoformat()


def run(command, cwd):
    return subprocess.run(command, cwd=cwd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', required=True, type=Path)
    args = parser.parse_args()
    commit = subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=ROOT).decode().strip()
    identity, start = source_identity(ROOT), now()
    npm = 'npm.cmd' if os.name == 'nt' else 'npm'
    with tempfile.TemporaryDirectory(prefix='makerverse-browser-') as temp:
        repo = Path(temp) / 'repo'
        for command, cwd in ((['git', 'clone', '--quiet', '--shared', '--no-checkout', str(ROOT), str(repo)], ROOT),
                             (['git', 'config', 'core.autocrlf', 'false'], repo),
                             (['git', 'checkout', '--quiet', '--detach', commit], repo)):
            if run(command, cwd).returncode:
                raise ValueError('Disposable checkout failed')
        if source_identity(repo) != identity:
            raise ValueError('Disposable source mismatch')
        frontend = repo / 'frontend'
        install = run([npm, 'ci', '--offline', '--no-audit', '--no-fund'], frontend)
        if install.returncode:
            install = run([npm, 'ci', '--no-audit', '--no-fund'], frontend)
        if install.returncode:
            raise ValueError('Locked dependency installation failed')
        result = run([npm, 'run', 'test:e2e:browser', '--', 'tests/accessibility.spec.ts',
                      'tests/visual-matrix.spec.ts', '--reporter=line', '--retries=0'], frontend)
        output = result.stdout.decode('utf-8', errors='replace')
        count = re.search(r'\b(\d+) passed \(', output)
        if result.returncode or not count or re.search(r'\b\d+ (?:failed|skipped|flaky)\b', output):
            raise ValueError('Browser suite failed or was incomplete')
        if source_identity(ROOT) != identity or source_identity(repo) != identity:
            raise ValueError('Source changed during browser verification')
        report = dict(schemaVersion=1, scope='local-prototype-browser', sourceCommit=commit,
                      sourceIdentity=identity, startUtc=start, endUtc=now(), passed=int(count[1]),
                      skipped=0, retried=0, exitCode=0, outputSha256=hashlib.sha256(result.stdout).hexdigest(),
                      limitations=['Prototype visual and accessibility tests only',
                                   'Authenticated journeys require disposable backend and database'])
    report['cleanupVerified'] = not Path(temp).exists()
    if not report['cleanupVerified']:
        raise ValueError('Disposable cleanup failed')
    args.output.write_bytes((json.dumps(report, indent=2) + '\n').encode())
    print('Browser tests passed:', report['passed'])


if __name__ == '__main__':
    main()
