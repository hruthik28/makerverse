"""Local execution receipts. These never authorize releases or target operations."""
import hashlib
import json
import subprocess
import sys
import datetime as dt
from pathlib import Path
from evaluate import ROOT, source_identity, safe, sha

COMMANDS = {
    'governance': ['ops/readiness', 'test_governance_v2.py'],
    'release-authorization': ['ops/ci', 'test_release_authorization.py'],
}


def tooling_identity(root=ROOT):
    names = ('ops/readiness/governance_v2.py', 'ops/readiness/governance_execution.py',
             'ops/ci/release_authorization.py', 'docs/governance/owner-ai-governance-v2.json')
    return hashlib.sha256(''.join(n + ' ' + sha(root / n) + '\\n' for n in names).encode()).hexdigest()


def validate(record, root=ROOT):
    if (record.get('schemaVersion') != 1 or record.get('scope') != 'local' or
            record.get('sourceIdentity') != source_identity(root) or
            record.get('sourceIdentityAfter') != record.get('sourceIdentity') or
            record.get('toolingIdentity') != tooling_identity(root) or
            record.get('commandId') not in COMMANDS or record.get('exitCode') != 0):
        raise ValueError('Invalid local execution receipt')
    if record.get('sourceCommit') != subprocess.check_output(
            ['git', 'rev-parse', 'HEAD'], cwd=root, text=True).strip():
        raise ValueError('Commit mismatch')
    log = safe(root, record['log']['path'])
    if sha(log) != record['log']['sha256']:
        raise ValueError('Execution log mismatch')
    return True


def main():
    import argparse
    p = argparse.ArgumentParser()
    sub = p.add_subparsers(dest='action', required=True)
    run = sub.add_parser('run')
    run.add_argument('--command', choices=COMMANDS, required=True)
    run.add_argument('--output', required=True)
    check = sub.add_parser('verify')
    check.add_argument('--receipt', required=True)
    a = p.parse_args()
    if a.action == 'verify':
        validate(json.loads(safe(ROOT, a.receipt).read_text(encoding='utf-8-sig')))
        print('Local receipt integrity verified')
        return 0
    out = (ROOT / a.output).resolve()
    if not out.is_relative_to(ROOT.resolve()) or out.exists():
        p.error('New repository-relative output directory required')
    out.mkdir(parents=True)
    folder, pattern = COMMANDS[a.command]
    cmd = [sys.executable, '-B', '-m', 'unittest', 'discover', '-s', folder, '-p', pattern]
    before = source_identity()
    commit = subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=ROOT, text=True).strip()
    start = dt.datetime.now(dt.timezone.utc).isoformat()
    result = subprocess.run(cmd, cwd=ROOT, capture_output=True, check=False)
    log = out / 'execution.log'
    log.write_bytes(result.stdout + result.stderr)
    record = dict(schemaVersion=1, scope='local', commandId=a.command, command=cmd[1:],
                  sourceCommit=commit, sourceIdentity=before, sourceIdentityAfter=source_identity(),
                  toolingIdentity=tooling_identity(),
                  startedAt=start, completedAt=dt.datetime.now(dt.timezone.utc).isoformat(),
                  exitCode=result.returncode, log=dict(path=log.relative_to(ROOT).as_posix(), sha256=sha(log)))
    (out / 'receipt.json').write_text(json.dumps(record, indent=2) + '\n', encoding='utf-8')
    return result.returncode if before == record['sourceIdentityAfter'] else 1


if __name__ == '__main__':
    raise SystemExit(main())
