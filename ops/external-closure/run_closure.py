"""Re-evaluate closure without target access or modifying the preserved baseline."""
import argparse
import datetime as dt
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys
import uuid

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/readiness'))
from evaluate import sha, source_identity
from automation_identity import automation_identity

BASE = 'docs/evidence/operational-readiness-2eefd6cb714b45f285acf1f58f93610c'


def now():
    return dt.datetime.now(dt.timezone.utc).isoformat()


def write(path, data):
    with path.open('x', encoding='utf-8') as stream:
        json.dump(data, stream, indent=2)
        stream.write('\n')


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    out = args.output.resolve()
    if (out.parent != (ROOT / 'docs/evidence').resolve() or
            not re.fullmatch(r'external-closure-[0-9a-f]{32}', out.name) or
            not (out / 'baseline-references.json').is_file() or (out / 'execution.json').exists()):
        parser.error('A new external-closure package with preserved references is required')
    rel = out.relative_to(ROOT).as_posix()
    py = sys.executable
    commands = [
        ('baseline', [py, '-B', 'ops/external-closure/verify_baseline.py', '--references', rel + '/baseline-references.json'], 0),
        ('discovery', [py, '-B', 'ops/external-closure/inspect_environment.py', '--output', rel + '/environment-discovery.json'], 0),
        ('visual', [py, '-B', 'docs/closure/visual-verify.py'], 0),
        ('paper-history', [py, '-B', 'ops/readiness/audit_paper_history.py', '--output', rel + '/paper-history.json'], 0),
        ('migration-catalog', [py, '-B', 'ops/readiness/verify_migrations.py'], 0),
        ('target-tests', [py, '-B', '-m', 'unittest', 'discover', '-s', 'ops/readiness', '-p', 'test_target_submission.py'], 0),
        ('engine-tests', [py, '-B', '-m', 'unittest', 'discover', '-s', 'ops/readiness', '-p', 'test_evaluate.py'], 0),
        ('preflight', [py, '-B', 'ops/readiness/evaluate.py', '--evidence', BASE + '/local-evidence.json',
                       '--registry', BASE + '/requirements.json', '--local-run', BASE + '/regression-run.json',
                       '--output', rel + '/evaluation'], 2),
        ('inventory', [py, '-B', 'ops/readiness/blocker_inventory.py', '--evaluation', rel + '/evaluation/evaluation.json',
                       '--output', rel + '/blocker-inventory.json'], 0),
        ('requests', [py, '-B', 'ops/readiness/decision_package.py', '--evaluation', rel + '/evaluation/evaluation.json',
                      '--output', rel + '/decision-requests.json'], 0),
    ]
    identity, tooling, start = source_identity(), automation_identity(), now()
    results = []
    for name, command, expected in commands:
        begin = now()
        try:
            proc = subprocess.run(command, cwd=ROOT, capture_output=True, timeout=180, check=False)
            code, output = proc.returncode, proc.stdout + proc.stderr
        except subprocess.TimeoutExpired:
            code, output = 124, b''
        except OSError:
            code, output = 127, b''
        summary = re.findall(rb'Ran [0-9]+ tests? in [0-9.]+s|Verified [0-9]+ pending WP11 items', output)
        results.append(dict(stage=name, command=command, startUtc=begin, endUtc=now(),
                            exitCode=code, expectedExitCode=expected,
                            outputSha256=hashlib.sha256(output).hexdigest(),
                            summary=[s.decode('ascii') for s in summary]))
        if code != expected:
            break
    after, tooling_after = source_identity(), automation_identity()
    success = len(results) == len(commands) and all(r['exitCode'] == r['expectedExitCode'] for r in results)
    success = success and identity == after and tooling == tooling_after
    scripts = [ROOT / 'ops/external-closure' / name for name in ('run_closure.py', 'inspect_environment.py', 'verify_baseline.py')]
    write(out / 'execution.json', dict(schemaVersion=1, runId=uuid.uuid4().hex, startUtc=start, endUtc=now(),
          sourceIdentity=identity, sourceIdentityAfter=after, automationIdentity=tooling,
          automationIdentityAfter=tooling_after, commands=results,
          closureToolSha256={p.relative_to(ROOT).as_posix(): sha(p) for p in scripts},
          targetOperations=0, ownerDecisionsAccepted=0, cleanup='NO_TARGET_RESOURCES_CREATED',
          result='PASS_LOCAL_CLOSURE_CHECKS' if success else 'FAILED'))
    print('Closure checks:', 'PASS' if success else 'FAILED', 'Evidence:', rel)
    return 0 if success else 1


if __name__ == '__main__':
    raise SystemExit(main())
