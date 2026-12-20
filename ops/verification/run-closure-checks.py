"""Run offline closure checks and record results without retaining diagnostic output."""
import datetime
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
PYTHON = sys.executable
PWSH = ['pwsh', '-NoProfile', '-File']
NPM = 'npm.cmd' if os.name == 'nt' else 'npm'
CHECKS = [
    ('.', [PYTHON, '-B', '-m', 'unittest', 'discover', '-s', 'ops/verification', '-p', 'test_*.py']),
    ('.', [PYTHON, '-B', '-m', 'unittest', 'discover', '-s', 'ops/closure-resource', '-p', 'test_*.py']),
    ('.', [PYTHON, '-B', '-m', 'unittest', 'discover', '-s', 'ops/closure', '-p', 'test_*.py']),
    ('.', [PYTHON, '-B', 'docs/closure/visual-verify.py']),
    ('.', [PYTHON, '-B', 'docs/closure/visual-archive-verify.py']),
    ('.', PWSH + ['ops/security/Test-RedactedSecurityConfiguration.Tests.ps1']),
    ('.', PWSH + ['ops/security/Test-TargetSecurityEvidence.Tests.ps1']),
    ('.', PWSH + ['ops/closure/Test-SecurityHandoff.Tests.ps1']),
    ('.', PWSH + ['ops/recovery/Test-RecoveryEvidence.Tests.ps1']),
    ('.', PWSH + ['ops/verification/Test-WP14Blockers.Tests.ps1']),
    ('.', PWSH + ['ops/verification/Test-WP14Evidence.Tests.ps1']),
    ('.', PWSH + ['ops/verification/Test-EvidenceProvenance.ps1']),
    ('frontend', [NPM, 'run', 'test:unit']),
    ('frontend', [NPM, 'run', 'build']),
]


def now():
    return datetime.datetime.now(datetime.timezone.utc).isoformat()


def main():
    results = []
    for directory, command in CHECKS:
        start = now()
        try:
            result = subprocess.run(command, cwd=ROOT / directory, stdout=subprocess.PIPE,
                                    stderr=subprocess.STDOUT, timeout=240, check=False)
            code, output = result.returncode, result.stdout
        except subprocess.TimeoutExpired as error:
            code, output = 124, error.stdout or b''
        except OSError:
            code, output = 127, b''
        text = output.decode('utf-8', errors='replace')
        results.append(dict(directory=directory, command=command, startUtc=start, endUtc=now(),
                            exitCode=code, outputSha256=hashlib.sha256(output).hexdigest(),
                            outputLines=len(text.splitlines()),
                            summary=[line.strip()[:180] for line in text.splitlines()
                                     if any(word in line.lower() for word in ('ran ', 'passed', 'tests ', 'failures=', 'verified ', 'scenarios'))][-8:]))
        print(f'{code}: {command[-1]}', file=sys.stderr, flush=True)
    print(json.dumps(dict(environment='local', checks=results), indent=2))
    return int(any(r['exitCode'] for r in results))


if __name__ == '__main__':
    raise SystemExit(main())
