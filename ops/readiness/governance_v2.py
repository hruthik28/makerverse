"""Versioned owner-approved Book/Brick applicability projection.

The original evaluator remains responsible for evidence verification. This
policy only changes applicability of the four explicitly excluded shared gates.
"""
import hashlib
import json
from pathlib import Path

POLICY = Path(__file__).resolve().parents[2] / 'docs/governance/owner-ai-governance-v2.json'
POLICY_SHA256 = 'e0fc23e1980cea48a63c4307b087e21b96a1351790ebc34df99320b3580c59b9'
SHARED = {
    'shared-assistance': 'NOT_AUTHORIZED',
    'shared-workflow': 'NOT_AUTHORIZED',
    'shared-assistance-implementation': 'NOT_SATISFIED',
    'shared-workflow-implementation': 'NOT_SATISFIED',
}


def policy_identity(policy):
    return hashlib.sha256(json.dumps(policy, sort_keys=True, separators=(',', ':'),
                                     ensure_ascii=False).encode()).hexdigest()


def project(report):
    policy = json.loads(POLICY.read_text(encoding='utf-8-sig'))
    if policy_identity(policy) != POLICY_SHA256:
        raise ValueError('Unrecognized governance policy')
    if (report['registrySha256'] != policy['registrySha256'] or
            set(policy['sharedExclusion']) != set(SHARED)):
        raise ValueError('Governance registry or scope mismatch')
    rows = report['gates']
    ids = [r['id'] for r in rows]
    registry = json.loads((POLICY.parents[2] / 'ops/readiness/requirements.json').read_text(encoding='utf-8-sig'))
    if len(ids) != len(set(ids)) or set(ids) != {g['id'] for g in registry['gates']}:
        raise ValueError('Incomplete gate inventory')
    for row in rows:
        if row['id'] in SHARED and row['status'] != SHARED[row['id']]:
            raise ValueError('Unexpected shared gate disposition')
    projected = []
    for row in rows:
        item = dict(row, originalStatus=row['status'])
        if row['id'] in SHARED:
            item.update(status='NOT_APPLICABLE', closure=None,
                        applicabilityDecision=policy['policyId'])
        projected.append(item)
    # Re-evaluate only the release dependency edge after the original verifier
    # has verified a real signed release attestation. No other evidence is promoted.
    by_id = {r['id']: r for r in projected}
    release = by_id['release']
    success = {'PASS_LOCAL', 'PASS_TARGET', 'PASS_OWNER_APPROVED', 'NOT_APPLICABLE'}
    if (release['status'] == 'NOT_SATISFIED' and
            'pinned authority attestation verified' in release.get('checks', []) and
            all(by_id[d['id']]['status'] in success for d in release['dependencies'])):
        release.update(status='PASS_OWNER_APPROVED', closure=None)
    state = 'FAILED' if any(r['status'] == 'FAILED' for r in projected) else (
        'READY_FOR_AUTHORIZED_RELEASE' if release['status'] == 'PASS_OWNER_APPROVED' else 'BLOCKED')
    return dict(report, gates=projected, release=state, governanceVersion=2,
                governancePolicySha256=POLICY_SHA256, originalRelease=report['release'])



def main():
    """Run the historical evaluator first, then apply the pinned v2 scope policy."""
    import argparse
    import subprocess
    import sys
    import tempfile
    p = argparse.ArgumentParser()
    p.add_argument('--evidence', default='ops/readiness/evidence.json')
    p.add_argument('--local-run')
    p.add_argument('--trust-policy')
    p.add_argument('--trust-sha256')
    p.add_argument('--output', required=True)
    args = p.parse_args()
    root = POLICY.parents[2]
    out = Path(args.output).resolve()
    if out.exists():
        p.error('Output directory must not exist')
    with tempfile.TemporaryDirectory() as temp:
        original = Path(temp) / 'original'
        cmd = [sys.executable, '-B', str(root / 'ops/readiness/evaluate.py'),
               '--evidence', args.evidence, '--output', str(original)]
        for flag, value in (('--local-run', args.local_run), ('--trust-policy', args.trust_policy),
                            ('--trust-sha256', args.trust_sha256)):
            if value:
                cmd.extend([flag, value])
        run = subprocess.run(cmd, cwd=root, capture_output=True, text=True, check=False)
        if run.returncode not in (0, 2) or not (original / 'evaluation.json').is_file():
            print('Original evaluator failed', file=sys.stderr)
            return 1
        raw = (original / 'evaluation.json').read_bytes()
        try:
            result = project(json.loads(raw))
        except (ValueError, KeyError, OSError) as error:
            print('Governance validation failed:', error, file=sys.stderr)
            return 1
        result['originalEvaluationSha256'] = hashlib.sha256(raw).hexdigest()
        out.mkdir(parents=True, exist_ok=False)
        (out / 'original-evaluation.json').write_bytes(raw)
        (out / 'evaluation.json').write_text(json.dumps(result, indent=2) + '\n', encoding='utf-8')
        (out / 'evaluation.md').write_text('# V2 acceptance\n\n' + result['release'] + '\n\n' +
            '\n'.join('- ' + g['id'] + ' — ' + g['status'] for g in result['gates']) + '\n', encoding='utf-8')
        print(result['release'])
        return 1 if result['release'] == 'FAILED' else 0 if result['release'] == 'READY_FOR_AUTHORIZED_RELEASE' else 2


if __name__ == '__main__':
    raise SystemExit(main())
