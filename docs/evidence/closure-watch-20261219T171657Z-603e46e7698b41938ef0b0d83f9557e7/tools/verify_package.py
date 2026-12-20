"""Verify the byte inventory and recorded local checks of a sealed package."""
import argparse
import collections
import json
from pathlib import Path
import sys

from inspect_submission import ROOT, CAMPAIGN, MANIFEST_PIN, HEX, digest, read_json, bundle_file


def verify(manifest, pin):
    manifest = manifest.absolute()
    if not HEX.fullmatch(pin) or digest(manifest) != pin:
        raise ValueError('Package manifest pin mismatch')
    root = manifest.parent.resolve()
    data = read_json(manifest)
    if data['schemaVersion'] != 1 or data['scope'] != 'local-external-closure-preparation':
        raise ValueError('Unsupported package')
    if data['canonicalManifestSha256'] != MANIFEST_PIN or digest(CAMPAIGN / 'manifest.json') != MANIFEST_PIN:
        raise ValueError('Canonical manifest mismatch')
    seen = {manifest}
    for item in data['artifacts']:
        path = bundle_file(root, item['path'])
        if path in seen or path.stat().st_size != item['bytes'] or digest(path) != item['sha256']:
            raise ValueError('Changed or duplicate package artifact')
        seen.add(path)
    pending, actual = [root], set()
    while pending:
        for path in pending.pop().iterdir():
            if path.is_symlink() or path.resolve() != path:
                raise ValueError('Linked package entry')
            if path.is_dir():
                pending.append(path)
            elif path.is_file():
                actual.add(path)
            else:
                raise ValueError('Unsupported package entry')
    if actual != seen:
        raise ValueError('Package inventory mismatch')
    execution = read_json(root / 'execution.json')
    if (execution['result'] != 'PASS_LOCAL_PREPARATION' or execution['targetOperations'] != 0 or
            execution['decisionsAccepted'] != 0 or execution['sourceIdentity'] != data['sourceIdentity'] or
            execution['sourceIdentityAfter'] != data['sourceIdentity'] or
            execution['automationIdentity'] != execution['automationIdentityAfter']):
        raise ValueError('Invalid execution record')
    expected = ['canonical', 'visual', 'visual-archive', 'intake-tests', 'target-tests', 'evaluator-tests', 'preflight']
    if [c['name'] for c in execution['checks']] != expected:
        raise ValueError('Incomplete check inventory')
    for check in execution['checks']:
        path = bundle_file(root, check['log'])
        if (check['exitCode'] != (2 if check['name'] == 'preflight' else 0) or
                check['exitCode'] != check['expectedExitCode'] or digest(path) != check['sha256']):
            raise ValueError('Invalid check result')
    evaluation = read_json(root / 'evaluation/evaluation.json')
    gates = evaluation['gates']
    if (len(gates) != 43 or len({g['id'] for g in gates}) != 43 or
            evaluation['sourceIdentity'] != data['sourceIdentity'] or evaluation['release'] != 'BLOCKED'):
        raise ValueError('Invalid gate evaluation')
    baseline = read_json(CAMPAIGN / 'evaluation/evaluation.json')['gates']
    if {g['id']: g['status'] for g in gates} != {g['id']: g['status'] for g in baseline}:
        raise ValueError('Gate dispositions differ from the canonical baseline')
    for item in data['toolSnapshots']:
        snapshot = bundle_file(root, item['snapshot'])
        if digest(snapshot) != item['sha256']:
            raise ValueError('Tool snapshot mismatch')
    counts = dict(collections.Counter(g['status'] for g in gates))
    if counts != dict(PASS_LOCAL=21, BLOCKED_EXTERNAL_EVIDENCE=10, BLOCKED_OWNER_DECISION=3,
                      NOT_AUTHORIZED=4, NOT_SATISFIED=4, NOT_APPLICABLE=1):
        raise ValueError('Unexpected gate disposition')
    return dict(status='PASS_LOCAL_PREPARATION', artifacts=len(data['artifacts']), gates=counts,
                manifestSha256=pin, release='BLOCKED')


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--manifest', type=Path, required=True)
    parser.add_argument('--sha256', required=True)
    args = parser.parse_args()
    try:
        print(json.dumps(verify(args.manifest, args.sha256), indent=2))
    except (ValueError, KeyError, TypeError, OSError) as error:
        print('Package rejected:', error, file=sys.stderr)
        raise SystemExit(1)
