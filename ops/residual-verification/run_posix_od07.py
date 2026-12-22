"""Run the offline OD-07 tests in a native disposable POSIX checkout."""
import argparse
import datetime as dt
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--repository', type=Path, required=True)
    parser.add_argument('--commit', required=True)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    if os.name != 'posix' or not re.fullmatch('[0-9a-f]{40}', args.commit):
        raise ValueError('POSIX host and full commit required')
    source = args.repository.resolve()
    # The mounted source is explicitly identified for this process only.
    env = dict(os.environ, GIT_CONFIG_COUNT='1', GIT_CONFIG_KEY_0='safe.directory', GIT_CONFIG_VALUE_0=str(source))
    start = dt.datetime.now(dt.timezone.utc).isoformat()
    with tempfile.TemporaryDirectory(prefix='makerverse-od07-') as temp:
        repo = Path(temp) / 'repo'
        for cmd, cwd in ((['git', 'clone', '--quiet', '--no-local', '--no-checkout', str(source), str(repo)], Path(temp)),
                         (['git', 'checkout', '--quiet', '--detach', args.commit], repo)):
            subprocess.run(cmd, cwd=cwd, env=env, check=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
        result = subprocess.run(['python3', '-B', '-m', 'unittest', 'discover', '-s', 'ops/release-dependencies',
                                 '-p', 'test_*.py'], cwd=repo, env=env, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
        output = result.stdout.decode('utf-8', errors='replace')
        count = re.search(r'Ran (\d+) tests?', output)
        if result.returncode or not count or re.search(r'\bskipped=\d+', output):
            raise ValueError('Offline POSIX suite failed or skipped tests')
    report = dict(schemaVersion=1, scope='local-posix-offline-od07', sourceCommit=args.commit,
                  startUtc=start, endUtc=dt.datetime.now(dt.timezone.utc).isoformat(), passed=int(count[1]),
                  exitCode=0, skipped=0, cleanupVerified=not Path(temp).exists(),
                  outputSha256=hashlib.sha256(result.stdout).hexdigest())
    if not report['cleanupVerified']:
        raise ValueError('Disposable cleanup failed')
    args.output.write_bytes((json.dumps(report, indent=2) + '\n').encode())
    print('Offline POSIX tests passed:', report['passed'])


if __name__ == '__main__':
    main()
