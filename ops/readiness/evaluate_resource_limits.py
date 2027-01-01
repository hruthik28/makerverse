"""Compare authenticated target measurements with separately approved OD-07 limits."""
import argparse
import datetime as dt
import importlib.util
import json
import math
from pathlib import Path

from evaluate import ROOT, load, registry_identity, sha, source_identity, timestamp, trusted_records

# Values recorded by the product owner in OD07_OWNER_APPROVAL_20261229.md.
# This policy is a comparison baseline, not a measurement or release approval.
APPROVED_VALUES = dict(pageDefault=20, pageMaximum=100, jsonBodyBytes=2 * 1024**2,
                       studioConfigurationBytes=1024**2, brickPlacements=2000,
                       completedExportBytes=50 * 1024**2, brickExportBytes=10 * 1024**2,
                       exportDeadlineMs=30000, concurrentExports=2, peakRssPercentExclusive=70)


def approved_values(values):
    if (not isinstance(values, dict) or set(values) != set(APPROVED_VALUES)
            or any(type(values[k]) is not int or values[k] != v for k, v in APPROVED_VALUES.items())):
        raise ValueError('All ten approved OD-07 values must match the recorded policy')
    return values


def compare(runs, policy):
    if policy.get('schemaVersion') != 2:
        raise ValueError('Version 2 approved policy required')
    limits = approved_values(policy.get('approvedValues'))
    if not isinstance(runs, list) or not runs:
        raise ValueError('Measured runs required')
    violations = []
    for run in runs:
        for metric in ('durationMs', 'artifactBytes', 'placements', 'concurrency',
                       'jvmRssBytes', 'containerLimitBytes'):
            value = run[metric]
            if type(value) not in (int, float) or not math.isfinite(value) or value <= 0:
                raise ValueError('Invalid measurement: ' + metric)
        # The current workload is Brick CSV/PDF, so both output caps apply.
        ceilings = dict(durationMs=limits['exportDeadlineMs'], artifactBytes=min(
            limits['completedExportBytes'], limits['brickExportBytes']),
            placements=limits['brickPlacements'], concurrency=limits['concurrentExports'])
        for metric, limit in ceilings.items():
            if run[metric] > limit:
                violations.append(dict(runId=run['runId'], metric=metric, value=run[metric], limit=limit))
        if run['jvmRssBytes'] * 100 >= run['containerLimitBytes'] * limits['peakRssPercentExclusive']:
            violations.append(dict(runId=run['runId'], metric='jvmRssBytes',
                                   value=run['jvmRssBytes'],
                                   limitExclusivePercent=limits['peakRssPercentExclusive'],
                                   containerLimitBytes=run['containerLimitBytes']))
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
    if target['environmentId'] != data['environmentId'] or policy.get('environmentId') != data['environmentId']:
        raise ValueError('Environment mismatch')
    if data.get('memoryAccountingMethod') != 'process-vmrss-vmhwm-effective-cgroup-limit':
        raise ValueError('Application process RSS accounting must match the runtime budget')
    if approved_values(data.get('observedPolicyValues')) != approved_values(policy.get('approvedValues')):
        raise ValueError('Observed target configuration differs from approved policy')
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
