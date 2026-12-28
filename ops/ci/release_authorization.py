"""Verify protected, independently pinned release and migration attestations.

No signing or provisioning is performed here. Inputs must come from the
protected production environment, never from workflow-dispatch arguments.
"""
import base64
import binascii
import datetime as dt
import hashlib
import json
from pathlib import Path
import re
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'readiness'))
from evaluate import ROOT, registry_identity, source_identity, timestamp, unique, verify_signature

# Historical capability IDs remain stable across governance versions.
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'go-campaign'))
from book_brick_scope import PAPER, SHARED


def decode(raw):
    try:
        return base64.b64decode(raw, validate=True)
    except (ValueError, TypeError, binascii.Error) as error:
        raise ValueError('Invalid protected evidence encoding') from error


def parse(raw):
    return json.loads(raw, object_pairs_hook=unique,
                      parse_constant=lambda _: (_ for _ in ()).throw(ValueError('Invalid number')))


def verify(reference, commit, digest, service, policy_bytes, pin, bundle_bytes,
           identity, registry, evaluated, now=None):
    """Raise on any missing, mismatched, untrusted or expired input."""
    now = now or dt.datetime.now(dt.timezone.utc)
    if (not re.fullmatch(r'[0-9a-f]{40}', commit) or
            not re.fullmatch(r'sha256:[0-9a-f]{64}', digest) or
            not re.fullmatch(r'srv-[a-z0-9]+', service) or
            not re.fullmatch(r'[0-9a-f]{64}', pin) or
            hashlib.sha256(policy_bytes).hexdigest() != pin):
        raise ValueError('Invalid candidate or independent trust pin')
    policy = parse(policy_bytes)
    version = policy.get('schemaVersion')
    if version == 1:
        if set(policy) != {'schemaVersion', 'keys'} or not policy['keys']:
            raise ValueError('Invalid release trust policy')
    elif version == 2:
        from governance_v2 import POLICY_SHA256, policy_identity, POLICY
        governance = parse(POLICY.read_bytes())
        if (set(policy) != {'schemaVersion', 'keys', 'governancePolicySha256', 'ownerKeyId'} or
                policy['governancePolicySha256'] != POLICY_SHA256 or
                policy_identity(governance) != POLICY_SHA256 or
                not isinstance(policy['keys'], list) or len(policy['keys']) != 1 or
                policy['keys'][0].get('keyId') != policy['ownerKeyId']):
            raise ValueError('Invalid owner governance trust policy')
    elif version == 3:
        if (registry.get('schemaVersion') != 3 or
                set(policy) != {'schemaVersion', 'keys', 'governancePolicySha256', 'executorKeyId'} or
                policy['governancePolicySha256'] != registry_identity(registry['governance']) or
                not isinstance(policy['keys'], list) or len(policy['keys']) != 1 or
                policy['keys'][0].get('keyId') != policy['executorKeyId']):
            raise ValueError('Invalid version 3 executor trust policy')
    else:
        raise ValueError('Invalid release trust policy')
    keys = {}
    for key in policy['keys']:
        if not isinstance(key, dict) or not key.get('keyId') or key['keyId'] in keys:
            raise ValueError('Duplicate or invalid authority key')
        keys[key['keyId']] = key
    bundle = parse(bundle_bytes)
    governed = registry.get('schemaVersion') in (2, 3)
    full_scope = registry.get('schemaVersion') == 3
    if full_scope and version != 3:
        raise ValueError('Version 3 executor trust policy required')
    if set(bundle) != {'schemaVersion', 'release', 'migration'} or bundle['schemaVersion'] != (2 if governed else 1):
        raise ValueError('Incomplete authorization bundle')
    if governed:
        from governance import validate_governance, validate_execution, validate_release_grant
        policy_v2 = validate_governance(ROOT, registry)
    required = {'schemaVersion', 'id', 'keyId', 'authorityIdentity', 'kind', 'gate', 'signature',
                'sourceCommit', 'imageDigest', 'environmentId', 'scope', 'decision',
                'verifiedAt', 'expiresAt', 'evidence'}
    for name, kind, gate, decision in [('release', 'authorization', 'release', 'APPROVED'),
                                       ('migration', 'target', 'migration-target', 'VERIFIED')]:
        record = bundle[name]
        fields = required | ({'execution', 'ownerDecision'} if governed else set())
        if governed and name == 'release':
            fields |= {'releaseGrant'}
        if (not isinstance(record, dict) or set(record) != fields or record['schemaVersion'] != (2 if governed else 1) or
                not isinstance(record['id'], str) or not record['id'].strip() or
                record['kind'] != kind or record['gate'] != gate or record['decision'] != decision or
                record['scope'] != ('v1-included-capabilities' if full_scope else 'book-and-brick') or record['sourceCommit'] != commit or
                record['imageDigest'] != digest or record['environmentId'] != service):
            raise ValueError('Attestation scope mismatch')
        start, end = timestamp(record['verifiedAt']), timestamp(record['expiresAt'])
        if not start <= now < end or (end - start).total_seconds() > 86400:
            raise ValueError('Attestation is not currently valid')
        key = keys.get(record['keyId'])
        if key is None:
            raise ValueError('Unknown authority key')
        verify_signature(record, key)
        if governed:
            validate_execution(record, policy_v2)
            if name == 'release':
                validate_release_grant(record['releaseGrant'], commit, digest, service)
    if bundle['release']['id'] != reference or bundle['release']['id'] == bundle['migration']['id']:
        raise ValueError('Authorization reference mismatch')
    if version == 2:
        owner = keys[policy['ownerKeyId']]
        if any(record['keyId'] != policy['ownerKeyId'] or
               record['authorityIdentity'] != owner['authorityIdentity'] for record in bundle.values()
               if isinstance(record, dict)):
            raise ValueError('Both decisions must be signed by the pinned owner')
    elif version == 1 and not governed and (bundle['release']['keyId'] == bundle['migration']['keyId'] or
            bundle['release']['authorityIdentity'] == bundle['migration']['authorityIdentity'] or
            keys[bundle['release']['keyId']]['modulusHex'] == keys[bundle['migration']['keyId']]['modulusHex']):
        raise ValueError('Independent release and migration authorities required')
    elif version == 3:
        executor = keys[policy['executorKeyId']]
        if any(record['keyId'] != policy['executorKeyId'] or
               record['authorityIdentity'] != executor['authorityIdentity'] for record in bundle.values()
               if isinstance(record, dict)):
            raise ValueError('Both decisions must be signed by the pinned executor')
    migration = bundle['migration']['evidence']
    checks = {'isolatedRestore', 'backupVerified', 'migrationOrdering', 'backwardCompatibility',
              'rollbackVerified', 'dataIntegrity', 'leastPrivilege'}
    if (not isinstance(migration, dict) or set(migration) != {'checks', 'reportSha256', 'reportB64'} or
            not re.fullmatch(r'[0-9a-f]{64}', migration['reportSha256']) or
            set(migration['checks']) != checks or any(v is not True for v in migration['checks'].values())):
        raise ValueError('Verified migration and recovery evidence required')
    migration_bytes = decode(migration['reportB64'])
    if hashlib.sha256(migration_bytes).hexdigest() != migration['reportSha256']:
        raise ValueError('Migration report hash mismatch')
    migration_report = parse(migration_bytes)
    if (not isinstance(migration_report, dict) or
            set(migration_report) != {'sourceCommit', 'imageDigest', 'environmentId', 'checks'} or
            migration_report['sourceCommit'] != commit or migration_report['imageDigest'] != digest or
            migration_report['environmentId'] != service or migration_report['checks'] != migration['checks']):
        raise ValueError('Migration report scope mismatch')
    report = bundle['release']['evidence']
    if (not isinstance(report, dict) or set(report) != {'sourceIdentity', 'registrySha256', 'gates'} or
            report['sourceIdentity'] != identity or report['registrySha256'] != registry_identity(registry)):
        raise ValueError('Acceptance report identity mismatch')
    gates = report['gates']
    definitions = {g['id']: g for g in registry['gates']}
    if not isinstance(gates, dict) or set(gates) != set(definitions) or 'release' not in definitions:
        raise ValueError('Incomplete acceptance gate inventory')
    actual = {row['id']: row['status'] for row in evaluated}
    if len(actual) != len(evaluated) or actual != gates:
        raise ValueError('Signed gate map differs from independently evaluated results')
    if governed:
        from evaluate import safe, load
        visual = next((row for row in evaluated if row['id'] == 'visual-owner'), None)
        if not visual or not visual.get('artifacts'):
            raise ValueError('Candidate visual review required')
        review = load(safe(ROOT, visual['artifacts'][0]))
        if review.get('sourceCommit') != commit or review.get('imageDigest') != digest:
            raise ValueError('Visual review differs from release candidate')
    success = {'local': 'PASS_LOCAL', 'provenance': 'PASS_REBASELINED' if governed else 'PASS_LOCAL', 'target': 'PASS_TARGET',
               'resource-policy': 'PASS_TARGET', 'owner': 'PASS_OWNER_APPROVED',
               'authorization': 'PASS_OWNER_APPROVED', 'applicability': 'NOT_APPLICABLE'}
    if not (PAPER | SHARED) <= set(definitions):
        raise ValueError('Scope inventory differs from governing registry')
    if any(g not in definitions or gates.get(g) != (
               'PASS_OWNER_APPROVED' if full_scope and g in ('shared-assistance', 'shared-workflow') else
               'NOT_APPLICABLE' if governed and g in policy_v2['exclusions'] else
               'PASS_DELEGATED' if governed and definitions[g].get('kind') in ('owner', 'authorization') else
               success.get(definitions[g].get('kind')))
           for g in definitions['release'].get('dependsOn', []) if governed or g not in PAPER | SHARED):
        raise ValueError('Release prerequisites remain unsatisfied')
    if gates['release'] not in ({'PASS_DELEGATED'} if governed else {'NOT_AUTHORIZED', 'PASS_OWNER_APPROVED'}):
        raise ValueError('Invalid release gate disposition')
    if gates.get('migration-target') != 'PASS_TARGET' or gates.get('rollback-target') != 'PASS_TARGET':
        raise ValueError('Migration and rollback target gates must pass')
    return {'status': 'VERIFIED', 'authorizationId': reference, 'sourceCommit': commit,
            'imageDigest': digest, 'environmentId': service}
