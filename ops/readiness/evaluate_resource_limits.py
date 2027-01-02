"""Compare authenticated target measurements with separately approved OD-07 limits."""
import argparse
import datetime as dt
import importlib.util
import json
import math
from pathlib import Path
import re

from evaluate import (ROOT, load, registry_identity, sha, source_identity, timestamp, trusted_records,
                      validate_target_authorization)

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


def validate_policy_observations(manifest, data, scope):
    """Require independently hash-bound observations for all ten policy values."""
    observations = data.get('policyObservations')
    if not isinstance(observations, dict) or set(observations) != set(APPROVED_VALUES):
        raise ValueError('All ten target policy observations are required')
    base = manifest.resolve().parent
    for key, limit in APPROVED_VALUES.items():
        ref = observations[key]
        if not isinstance(ref, dict) or set(ref) != {'file', 'sha256'} or not isinstance(ref['file'], str):
            raise ValueError('Invalid policy observation reference')
        path = (base / ref['file']).resolve()
        if not path.is_relative_to(base) or not path.is_file() or sha(path) != ref['sha256']:
            raise ValueError('Policy observation hash or path mismatch')
        detail = load(path)
        fields = {'schemaVersion', 'policyKey', 'configuredValue', 'observedValue', 'environmentId',
                  'sourceIdentity', 'sourceCommit', 'imageDigest', 'authorizationReference',
                  'observedAt', 'originalEvidenceSha256'}
        if (set(detail) != fields or type(detail['schemaVersion']) is not int or detail['schemaVersion'] != 1 or
                detail['policyKey'] != key or type(detail['configuredValue']) is not int or
                type(detail['observedValue']) is not int or detail['configuredValue'] != limit or
                detail['observedValue'] != limit or
                any(detail[k] != scope[k] for k in ('environmentId', 'sourceIdentity', 'sourceCommit', 'imageDigest')) or
                detail['authorizationReference'] != data['authorizationReference'] or
                not timestamp(scope['windowStart']) <= timestamp(detail['observedAt']) <= timestamp(data['observedAt']) or
                not re.fullmatch('[0-9a-f]{64}', detail['originalEvidenceSha256'])):
            raise ValueError('Target policy observation mismatch: ' + key)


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
    if (target.get('status') != 'PASS_TARGET' or target.get('decision') != 'VERIFIED' or
            not target.get('expiresAt') or timestamp(target['expiresAt']) < now or
            not target.get('authorizationReference') or not target.get('evidence')):
        raise ValueError('Current authorized target attestation required')
    validate_target_authorization(ROOT, {'id': 'resource-target'}, {'artifacts': target['evidence']},
                                  target, records, identity, registry_sha)
    from target_submission import validate as validate_target
    validate_target(ROOT, target['evidence'], 'resource-target', identity, target['environmentId'],
                    timestamp(target['verifiedAt']), now, authorization=target['authorizationReference'])
    data, policy = load(manifest), load(limits)
    if data.get('authorizationReference') != target['authorizationReference']:
        raise ValueError('Resource observations lack the approved execution reference')
    if target['environmentId'] != data['environmentId'] or policy.get('environmentId') != data['environmentId']:
        raise ValueError('Environment mismatch')
    if data.get('memoryAccountingMethod') != 'process-vmrss-vmhwm-effective-cgroup-limit':
        raise ValueError('Application process RSS accounting must match the runtime budget')
    if approved_values(data.get('observedPolicyValues')) != approved_values(policy.get('approvedValues')):
        raise ValueError('Observed target configuration differs from approved policy')
    authorization, _ = records[target['authorizationReference']]
    scope = load(ROOT / authorization['evidence'][0]['path'])
    validate_policy_observations(manifest, data, scope)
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
