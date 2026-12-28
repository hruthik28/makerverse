"""Full V1 scope projection. Evidence decisions remain with the original evaluator."""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
SCOPE = ('Book Studio', 'Brick Studio', 'Paper Studio', 'Shared Assistance', 'Shared Workflow')
POLICY_SHA256 = 'ef9d12fcd82d0c865be2d88c3fc0a58239d52aa44da0645c8796b522a1e17f03'


def project(report):
    policy = (ROOT / 'docs/governance/OWNER_AI_GOVERNANCE_V3.md').read_bytes().replace(b'\r\n', b'\n')
    if hashlib.sha256(policy).hexdigest() != POLICY_SHA256:
        raise ValueError('Unrecognized governance policy')
    registry = json.loads((ROOT / 'ops/readiness/requirements.json').read_text(encoding='utf-8-sig'))
    ids = [g['id'] for g in report['gates']]
    if len(ids) != len(set(ids)) or set(ids) != {g['id'] for g in registry['gates']}:
        raise ValueError('Incomplete gate inventory')
    gates = [dict(g) for g in report['gates']]
    # The existing signed release verifier binds Book/Brick only.
    # It cannot authorize the expanded V1 scope.
    release = next(g for g in gates if g['id'] == 'release')
    if release['status'] in ('PASS_OWNER_APPROVED', 'PASS_LOCAL', 'PASS_TARGET'):
        release.update(status='NOT_AUTHORIZED', closure='Full V1 release authorization required.')
    return dict(report, gates=gates, release='BLOCKED', governanceVersion=3,
                governancePolicySha256=POLICY_SHA256, productScope=list(SCOPE))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--evidence', default='ops/readiness/evidence.json')
    parser.add_argument('--local-run')
    parser.add_argument('--trust-policy')
    parser.add_argument('--trust-sha256')
    parser.add_argument('--output', required=True)
    args = parser.parse_args()
    out = Path(args.output).resolve()
    if out.exists():
        parser.error('Output directory must not exist')
    import tempfile
    with tempfile.TemporaryDirectory() as temp:
        dest = Path(temp) / 'original'
        cmd = [sys.executable, '-B', str(ROOT / 'ops/readiness/evaluate.py'),
               '--evidence', args.evidence, '--output', str(dest)]
        for flag, value in (('--local-run', args.local_run), ('--trust-policy', args.trust_policy),
                            ('--trust-sha256', args.trust_sha256)):
            if value:
                cmd.extend([flag, value])
        result = subprocess.run(cmd, cwd=ROOT, capture_output=True, text=True)
        if result.returncode not in (0, 2) or not (dest / 'evaluation.json').is_file():
            print('Original evaluator failed', file=sys.stderr)
            return 1
        raw = (dest / 'evaluation.json').read_bytes()
        report = project(json.loads(raw))
        out.mkdir(parents=True)
        (out / 'original-evaluation.json').write_bytes(raw)
        (out / 'evaluation.json').write_text(json.dumps(report, indent=2) + '\n', encoding='utf-8')
        print(report['release'])
        return result.returncode


if __name__ == '__main__':
    raise SystemExit(main())
