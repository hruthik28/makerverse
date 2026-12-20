"""Validate supplemental workload variants against a sealed capacity report offline."""
import argparse
import hashlib
import itertools
import json
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/release-dependencies'))
import capacity as c


def cases():
    result = {}
    def add(name, profile, parameters, checks):
        result[name] = dict(profile=profile, parameters=parameters, checks=checks)
    for sort, direction, page in itertools.product(('updatedAt', 'createdAt', 'name'),
                                                   ('asc', 'desc'), ('first', 'middle', 'deep')):
        add(f'listing-{sort}-{direction}-{page}', 'listing',
            dict(sort=sort, direction=direction, page=page, limit=100),
            ['ownerIsolation', 'ordering', 'cursorContinuity'])
    for fmt in ('PDF', 'SVG'):
        add('book-' + fmt, 'book-export', dict(format=fmt),
            ['artifactIdentity', 'contentVerified', 'deterministic'])
    for binding, action in itertools.product(('SADDLE_STITCH', 'PAMPHLET_STITCH'), ('calculate', 'save')):
        checks = ['signatureCalculation', 'bindingDimensions']
        if action == 'save':
            checks.append('revisionIdentity')
        add(f'book-{binding}-{action}', 'book', dict(binding=binding, action=action), checks)
    for family in ('cube', 'cuboid', 'triangular-prism', 'square-pyramid'):
        for fit in (True, False):
            add(f'paper-{family}-fit-{str(fit).lower()}', 'paper-private',
                dict(family=family, fits=fit, action='assess'), ['geometryVerified', 'fitVerified'])
        for fmt in ('PDF', 'SVG'):
            add(f'paper-{family}-{fmt}', 'paper-private',
                dict(family=family, fits=True, format=fmt, action='private-export'),
                ['artifactIdentity', 'contentVerified', 'deterministic'])
    for action in ('edit', 'validate'):
        add('brick-' + action, 'brick', dict(placements=2000, action=action),
            ['placementIdentity', 'validationVerified'])
    return result


def sample_hash(row):
    encoded = json.dumps(row, sort_keys=True, separators=(',', ':'), allow_nan=False).encode('utf-8')
    return hashlib.sha256(encoded).hexdigest()


def safe_trace(root, row):
    if set(row) != {'path', 'sha256'} or not isinstance(row['path'], str):
        raise ValueError('Invalid trace reference')
    name = row['path']
    if not re.fullmatch(r'[A-Za-z0-9_-]+\.json', name) or not re.fullmatch('[0-9a-f]{64}', row['sha256']):
        raise ValueError('Invalid trace path or hash')
    path = root / name
    if path.is_symlink() or path.resolve().parent != root.resolve() or not path.is_file() or path.stat().st_size > 65536:
        raise ValueError('Unsafe or oversized trace')
    if c.digest(path) != row['sha256']:
        raise ValueError('Trace hash mismatch')
    return c.read(path)


def validate(capacity_dir, pin, index):
    c.verify(capacity_dir, pin)
    env = c.read(capacity_dir / 'environment.json')
    rows = c.observations(capacity_dir / 'observations.jsonl')
    samples = {sample_hash(row): row for row in rows}
    if len(samples) != len(rows):
        raise ValueError('Duplicate capacity observations')
    data = c.read(index)
    if set(data) != {'schemaVersion', 'capacityManifestSha256', 'traces'} or data['schemaVersion'] != 1:
        raise ValueError('Invalid coverage index')
    if data['capacityManifestSha256'] != pin:
        raise ValueError('Capacity identity mismatch')
    expected = cases()
    runs = {row['runId'] for row in rows}
    seen, used = set(), set()
    for reference in data['traces']:
        trace = safe_trace(index.parent, reference)
        fields = {'caseId', 'sampleSha256', 'runId', 'sourceIdentity', 'environmentId',
                  'artifactSha256', 'observedAt', 'parameters', 'status', 'assertions'}
        if set(trace) != fields or trace['caseId'] not in expected:
            raise ValueError('Invalid trace schema or case')
        case = expected[trace['caseId']]
        sample = samples.get(trace['sampleSha256'])
        if sample is None or trace['sampleSha256'] in used:
            raise ValueError('Missing or reused capacity sample')
        if (trace['sourceIdentity'] != env['sourceIdentity'] or trace['environmentId'] != env['environmentId'] or
                trace['artifactSha256'] != env['artifactSha256'] or trace['runId'] != sample['runId'] or
                trace['observedAt'] != sample['at'] or sample['profile'] != case['profile'] or
                sample['phase'] != 'steady' or trace['status'] != sample['status'] or trace['status'] != 200):
            raise ValueError('Trace identity or observation mismatch')
        canonical = lambda value: json.dumps(value, sort_keys=True, separators=(',', ':'), allow_nan=False)
        if (canonical(trace['parameters']) != canonical(case['parameters']) or
                canonical(trace['assertions']) != canonical({k: True for k in case['checks']}) or
                type(trace['status']) is not int):
            raise ValueError('Variant parameters or assertions mismatch')
        key = (trace['caseId'], trace['runId'])
        if key in seen:
            raise ValueError('Duplicate case repetition')
        seen.add(key)
        used.add(trace['sampleSha256'])
    missing = sorted((case, run) for case in expected for run in runs if (case, run) not in seen)
    if missing:
        raise ValueError(f'Missing {len(missing)} variant repetitions')
    return dict(structurallyValid=True, cases=len(expected), repetitions=len(runs),
                authorityVerified=False, limitsApproved=False, releaseAuthorized=False,
                environmentKind=env['environmentKind'])


def main():
    parser = argparse.ArgumentParser()
    sub = parser.add_subparsers(dest='command', required=True)
    sub.add_parser('cases')
    check = sub.add_parser('validate')
    check.add_argument('--capacity', type=Path, required=True)
    check.add_argument('--sha256', required=True)
    check.add_argument('--index', type=Path, required=True)
    a = parser.parse_args()
    try:
        result = cases() if a.command == 'cases' else validate(a.capacity, a.sha256, a.index)
        print(json.dumps(result, indent=2))
    except (ValueError, KeyError, TypeError, OSError) as error:
        print('Rejected:', error, file=sys.stderr)
        return 1
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
