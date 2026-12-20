"""Run offline closure checks into a new directory. No target operations."""
import argparse
import datetime as dt
import json
from pathlib import Path
import subprocess
import sys

from inspect_submission import ROOT, CAMPAIGN, MANIFEST_PIN, digest, read_json
from current_baseline import resolve, CONFIG
from build_register import build
from evaluate import source_identity
from automation_identity import automation_identity

HISTORY = {
    'operational-readiness-9f56a9c1137e4c9b85efe2687f3754ea': '308bc422d77c4392d5bd3c40ae6ee40d2ffcedbdc3e10015b6543354e0f4a40b',
    'current-source-regression-failure-20261219T143555Z': '9ff3fcf319d1f6fefbbde8cdd99287d2cfd96911b7d086c99259290c49494126',
}


def history():
    results = []
    for name, pin in HISTORY.items():
        directory = ROOT / 'docs/evidence' / name
        manifest = directory / 'manifest.json'
        if digest(manifest) != pin:
            raise ValueError('Historical manifest mismatch')
        data = read_json(manifest)
        entries = data.get('artifacts', data.get('files', []))
        for entry in entries:
            path = ROOT / entry['path'] if entry['path'].startswith('docs/') else directory / entry['path']
            if not path.resolve().is_relative_to(directory.resolve()) or digest(path) != entry['sha256']:
                raise ValueError('Historical artifact mismatch')
            if 'bytes' in entry and path.stat().st_size != entry['bytes']:
                raise ValueError('Historical artifact size mismatch')
        results.append(dict(manifest=name, sha256=pin, artifacts=len(entries)))
    return results


def main():
    global CAMPAIGN, MANIFEST_PIN
    CAMPAIGN, MANIFEST_PIN, _ = resolve()
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    out = args.output.resolve()
    if not out.is_relative_to(ROOT):
        parser.error('Output must be inside the workspace')
    out.mkdir(parents=True, exist_ok=False)
    now = lambda: dt.datetime.now(dt.timezone.utc).isoformat()
    start, source, automation = now(), source_identity(), automation_identity()
    if digest(CAMPAIGN / 'manifest.json') != MANIFEST_PIN:
        raise ValueError('Canonical manifest mismatch')
    historical = history()
    register = ('docs/closure/v1-current-intake-register.json' if (ROOT / CONFIG).exists()
                else 'docs/closure/v1-external-intake-register.json')
    if read_json(ROOT / register) != build():
        raise ValueError('Request register differs from pinned baseline')
    py = sys.executable
    commands = [
        ('canonical', [py, '-B', 'ops/readiness/verify_evidence.py', '--manifest', str(CAMPAIGN / 'manifest.json')], 0),
        ('visual', [py, '-B', 'ops/verification/verify-current-visual.py'], 0),
        ('visual-archive', [py, '-B', 'docs/closure/visual-archive-verify.py'], 0),
        ('intake-tests', [py, '-B', '-m', 'unittest', 'discover', '-s', 'ops/external-intake', '-p', 'test_*.py'], 0),
        ('target-tests', [py, '-B', '-m', 'unittest', 'discover', '-s', 'ops/readiness', '-p', 'test_target_submission.py'], 0),
        ('evaluator-tests', [py, '-B', '-m', 'unittest', 'discover', '-s', 'ops/readiness', '-p', 'test_evaluate.py'], 0),
        ('preflight', [py, '-B', 'ops/readiness/evaluate.py', '--evidence', (CAMPAIGN / 'local-evidence.json').relative_to(ROOT).as_posix(),
                       '--local-run', (CAMPAIGN / 'regression-run.json').relative_to(ROOT).as_posix(),
                       '--output', str(out / 'evaluation')], 2),
    ]
    checks = []
    for name, command, expected in commands:
        result = subprocess.run(command, cwd=ROOT, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, check=False)
        log = out / (name + '.log')
        log.write_bytes(result.stdout)
        checks.append(dict(name=name, command=command, exitCode=result.returncode, expectedExitCode=expected,
                           log=log.name, sha256=digest(log)))
        if result.returncode != expected:
            break
    success = len(checks) == len(commands) and all(c['exitCode'] == c['expectedExitCode'] for c in checks)
    after, tooling_after = source_identity(), automation_identity()
    success = success and source == after and automation == tooling_after
    record = dict(schemaVersion=1, startUtc=start, endUtc=now(), sourceIdentity=source,
                  sourceIdentityAfter=after, automationIdentity=automation, automationIdentityAfter=tooling_after,
                  historicalInventories=historical, checks=checks, targetOperations=0, decisionsAccepted=0,
                  result='PASS_LOCAL_PREPARATION' if success else 'FAILED')
    (out / 'execution.json').write_text(json.dumps(record, indent=2) + '\n', encoding='utf-8')
    print(record['result'])
    return 0 if success else 1


if __name__ == '__main__':
    raise SystemExit(main())
