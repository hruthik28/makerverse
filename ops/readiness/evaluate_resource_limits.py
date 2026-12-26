"""Compare authenticated target measurements with separately approved OD-07 limits."""
import argparse
import datetime as dt
import importlib.util
import json
import math
from pathlib import Path

from evaluate import ROOT, load, registry_identity, sha, source_identity, timestamp, trusted_records

METRICS = {'durationMs', 'cpuMs', 'jvmRssBytes', 'heapBytes', 'nonHeapBytes', 'containerLimitBytes',
           'containerPeakBytes', 'cgroupPeakBytes', 'artifactBytes'}


def validate_policy_coverage(policy):
    # These dimensions are identified by the governing resource specification.
    # The numerical values must come from a separately signed owner policy.
    limits = policy.get('limits')
    if not isinstance(limits, dict) or not {'durationMs', 'artifactBytes', 'jvmRssBytes'} <= set(limits):
        raise ValueError('Approved export duration, size and RSS limits required')


def validate_policy_identity(data, policy):
    for key in ('artifactSha256', 'configurationSha256'):
        if not data.get(key) or policy.get(key) != data[key]:
            raise ValueError('Approved resource policy identity mismatch: ' + key)


def compare(runs, policy):
    limits = policy.get('limits')
    if policy.get('schemaVersion') != 1 or not isinstance(limits, dict) or not limits or not set(limits) <= METRICS:
        raise ValueError('Invalid approved limits')
    for value in limits.values():
        if type(value) not in (int, float) or not math.isfinite(value) or value <= 0:
            raise ValueError('Invalid limit value')
    violations = []
    for run in runs:
        for metric, limit in limits.items():
            value = run[metric]
            if type(value) not in (int, float) or not math.isfinite(value) or value <= 0:
                raise ValueError('Invalid measurement')
            if value > limit or (metric == 'jvmRssBytes' and value == limit):
                violations.append(dict(runId=run['runId'], metric=metric, value=value, limit=limit))
    return violations


def validate_comparison(manifest, limits, records, target_id, owner_id, identity, now, registry_sha):
    spec = importlib.util.spec_from_file_location('resource_validate', ROOT / 'ops/closure-resource/validate.py')
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    module.validate(manifest)
    target, _ = records[target_id]
    owner, _ = records[owner_id]
    for record, gate, kind, file in ((target, 'resource-target', 'target', manifest),
                                     (owner, 'od07-owner', 'owner', limits)):
        reference = dict(path=file.resolve().relative_to(ROOT).as_posix(), sha256=sha(file))
        if (record['gate'] != gate or record['kind'] != kind or record['sourceIdentity'] != identity
                or record['registrySha256'] != registry_sha
                or reference not in record['evidence'] or timestamp(record['verifiedAt']) > now
                or ('expiresAt' in record and timestamp(record['expiresAt']) < now)):
            raise ValueError('Attestation does not authorize this comparison')
    data, policy = load(manifest), load(limits)
    module.validate_target_binding(data, identity, target.get('authorizationReference'))
    if target['environmentId'] != data['environmentId'] or policy.get('environmentId') != data['environmentId']:
        raise ValueError('Environment mismatch')
    validate_policy_coverage(policy)
    validate_policy_identity(data, policy)
    return compare(data['runs'], policy)


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--manifest', type=Path, required=True)
    p.add_argument('--limits', type=Path)
    p.add_argument('--trust-policy', type=Path)
    p.add_argument('--trust-sha256')
    p.add_argument('--target-attestation')
    p.add_argument('--limit-attestation')
    args = p.parse_args()
    if not all((args.limits, args.trust_policy, args.trust_sha256, args.target_attestation, args.limit_attestation)):
        print(json.dumps(dict(status='BLOCKED_OWNER_DECISION', reason='Approved limits and authenticated target evidence required')))
        return 2
    try:
        records = trusted_records(ROOT, args.trust_policy, args.trust_sha256)
        now, identity = dt.datetime.now(dt.timezone.utc), source_identity()
        violations = validate_comparison(args.manifest.resolve(), args.limits.resolve(), records,
                                         args.target_attestation, args.limit_attestation, identity, now,
                                         registry_identity(load(ROOT / 'ops/readiness/requirements.json')))
        print(json.dumps(dict(status='NOT_SATISFIED' if violations else 'PASS_TARGET', violations=violations,
                              releaseAuthorized=False), indent=2))
        return int(bool(violations))
    except (ValueError, KeyError, TypeError, OSError) as error:
        print(json.dumps(dict(status='FAILED', reason=str(error))))
        return 1


if __name__ == '__main__':
    raise SystemExit(main())
