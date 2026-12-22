"""Offline target templates and authenticated evidence inspection. No target I/O."""
import argparse
import datetime as dt
import json
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/readiness'))
from evaluate import evaluate, load, registry_identity, safe, source_identity, trusted_records
from target_submission import REQUIRED


def template(gate):
    if gate not in REQUIRED:
        raise ValueError('Unknown target gate')
    return dict(schemaVersion=1, scope='unsigned-collection-worksheet', gate=gate,
                sourceIdentity=source_identity(), environmentId=None, authorizationReference=None,
                artifactDigest=None, configurationDigest=None, operatorReference=None,
                independentReviewerReference=None, windowStartUtc=None, windowEndUtc=None,
                cleanupVerified=None, checks=[dict(id=key, result='NOT_EXECUTED', observedAt=None,
                    expected=None, observed=None, evidence=[]) for key in sorted(REQUIRED[gate])])


def inspect(evidence, policy, pin, gate, environment, authorization):
    if gate not in REQUIRED or not environment or not authorization:
        raise ValueError('Target gate, environment and authorization reference required')
    if not policy or not pin:
        raise ValueError('Independently pinned trust policy required')
    registry = load(ROOT / 'ops/readiness/requirements.json')
    identity = source_identity()
    now = dt.datetime.now(dt.timezone.utc)
    records = trusted_records(ROOT, policy, pin)
    data = load(safe(ROOT, evidence))
    rows = [r for r in data['records'] if r['gate'] == gate]
    if len(rows) != 1 or rows[0]['id'] not in records:
        raise ValueError('One signed target record required')
    record = records[rows[0]['id']][0]
    if (record.get('kind') != 'target' or record.get('environmentId') != environment or
            record.get('authorizationReference') != authorization or record.get('sourceIdentity') != identity or
            record.get('registrySha256') != registry_identity(registry)):
        raise ValueError('Signed target scope mismatch')
    results = evaluate(ROOT, registry, data, identity, now, records)
    result = next(r for r in results if r['id'] == gate)
    if result['status'] == 'FAILED' or result['status'] not in ('PASS_TARGET', 'NOT_SATISFIED'):
        raise ValueError('Target evidence rejected: ' + ', '.join(result['checks']))
    return dict(gate=gate, disposition=result['status'], dependencies=result['dependencies'],
                checks=result['checks'], executionEnabled=False, releaseAuthorized=False)


def main():
    p = argparse.ArgumentParser()
    sub = p.add_subparsers(dest='command', required=True)
    t = sub.add_parser('template')
    t.add_argument('--gate', choices=sorted(REQUIRED), required=True)
    t.add_argument('--output', type=Path, required=True)
    i = sub.add_parser('inspect')
    for key in ('evidence', 'trust-policy', 'trust-sha256', 'gate', 'environment', 'authorization-reference'):
        i.add_argument('--' + key, required=True)
    args = p.parse_args()
    try:
        if args.command == 'template':
            result = template(args.gate)
            with args.output.open('x', encoding='utf-8', newline='\n') as f:
                json.dump(result, f, indent=2)
                f.write('\n')
            return 0
        result = inspect(args.evidence, args.trust_policy, args.trust_sha256, args.gate,
                         args.environment, args.authorization_reference)
        print(json.dumps(result, indent=2))
        return 0 if result['disposition'] == 'PASS_TARGET' else 2
    except (ValueError, KeyError, TypeError, OSError, StopIteration) as error:
        print('Target evidence rejected:', error, file=sys.stderr)
        return 1


if __name__ == '__main__':
    raise SystemExit(main())
