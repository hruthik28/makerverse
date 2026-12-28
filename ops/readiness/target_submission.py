"""Validate signed target submission contents offline. Never connects to a target."""
import importlib.util
import json
import re
from pathlib import Path
import subprocess

from evaluate import ROOT, load, sha, timestamp, verify_artifact

REQUIRED = {
    'resource-target': {'csv-sequential', 'csv-concurrent', 'pdf-sequential', 'pdf-concurrent', 'correctness', 'fingerprints', 'memory', 'cleanup'},
    'cursor-target': {'cursor-key-custody', 'key-rotation', 'revocation', 'retained-decrypt', 'nonce-uniqueness', 'clock-authority'},
    'proxy-target': {'proxy-peers', 'header-sanitization', 'direct-access', 'request-path'},
    'security-target': {'authentication-session', 'reset-verification', 'csrf-origin', 'ownership', 'rate-limits',
                        'redaction', 'database-privileges', 'findings-disposition', 'key-custody', 'key-rotation'},
    'clock-target': {'clock-authority', 'clock-fencing', 'restart', 'unavailable-authority'},
    'recovery-target': {'backup-integrity', 'restore', 'migration-history', 'schema', 'data', 'ownership', 'privileges', 'rpo-rto', 'cleanup'},
    'deployment-configuration': {'configuration', 'secret-references', 'dependency-health', 'proxy', 'clock', 'artifact-integrity'},
    'migration-target': {'migration-order', 'migration-compatibility', 'backup-integrity', 'application-compatibility', 'irreversible-operations'},
    'rollback-target': {'restore', 'rollback-readiness', 'irreversible-operations', 'rpo-rto', 'monitoring', 'cleanup'},
}
for checks in REQUIRED.values():
    checks.add('cleanup')


def run_validator(command):
    try:
        if subprocess.run(command, capture_output=True, timeout=120, check=False).returncode:
            raise ValueError('Target handoff rejected')
    except (subprocess.TimeoutExpired, OSError) as error:
        raise ValueError('Target handoff validation unavailable') from error


def validate_migration_report(report, catalog, backup_hash, identity, environment, authorization, observed):
    fields = {'schemaVersion', 'environmentId', 'sourceIdentity', 'authorizationReference', 'observedAt',
              'migrations', 'backupSha256', 'applicationCompatible', 'irreversibleReviewed', 'cleanupVerified'}
    if (set(report) != fields or report['schemaVersion'] != 1 or report['environmentId'] != environment or
            report['sourceIdentity'] != identity or report['authorizationReference'] != authorization or
            timestamp(report['observedAt']) > observed or report['migrations'] != catalog or
            report['backupSha256'] != backup_hash or not re.fullmatch(r'[0-9a-f]{64}', backup_hash) or
            any(report[k] is not True for k in ('applicationCompatible', 'irreversibleReviewed', 'cleanupVerified'))):
        raise ValueError('Migration compatibility, backup or catalog mismatch')


def validate(root, artifacts, gate, identity, environment, verified_at, now, max_age=None, authorization=None,
             required_active_users=None):
    if gate not in REQUIRED or not artifacts:
        raise ValueError('Unknown target gate or missing submission')
    submission_path = verify_artifact(root, artifacts[0])
    data = load(submission_path)
    fields = {'schemaVersion', 'gate', 'environmentKind', 'environmentId', 'sourceIdentity', 'observedAt',
              'authorizationReference', 'cleanupVerified', 'checks', 'attachments'}
    if set(data) != fields or data['schemaVersion'] != 1 or data['gate'] != gate:
        raise ValueError('Invalid target submission schema or gate')
    if data['environmentKind'] != 'target' or data['environmentId'] != environment or data['sourceIdentity'] != identity:
        raise ValueError('Target submission environment or source mismatch')
    if not isinstance(data['authorizationReference'], str) or not data['authorizationReference'].strip() or not authorization:
        raise ValueError('Target execution authorization reference required')
    if authorization is not None and data['authorizationReference'] != authorization:
        raise ValueError('Target execution authorization mismatch')
    observed = timestamp(data['observedAt'])
    if observed > verified_at or verified_at > now or (max_age is not None and (now - observed).total_seconds() > max_age):
        raise ValueError('Target observation is future or stale')
    if data['cleanupVerified'] is not True:
        raise ValueError('Target cleanup unverified')
    attachments = {}
    for item in data['attachments']:
        if set(item) != {'role', 'path', 'sha256'} or item['role'] in attachments:
            raise ValueError('Invalid or duplicate target attachment')
        attachments[item['role']] = verify_artifact(root, item)
    if not attachments:
        raise ValueError('Target evidence attachments required')
    seen = set()
    for check in data['checks']:
        if set(check) != {'id', 'result', 'observedAt', 'attachment'} or check['id'] in seen:
            raise ValueError('Invalid or duplicate target check')
        seen.add(check['id'])
        if check['result'] != 'PASS' or check['attachment'] not in attachments or timestamp(check['observedAt']) > observed:
            raise ValueError('Target check failed or uncorroborated')
        if max_age is not None and (now - timestamp(check['observedAt'])).total_seconds() > max_age:
            raise ValueError('Stale target check')
        observation = load(attachments[check['attachment']])
        required = {'schemaVersion', 'gate', 'checkId', 'environmentId', 'sourceIdentity', 'authorizationReference',
                    'observedAt', 'result', 'expected', 'observed', 'evidence'}
        if (set(observation) != required or observation['schemaVersion'] != 1 or observation['gate'] != gate or
                observation['checkId'] != check['id'] or observation['environmentId'] != environment or
                observation['sourceIdentity'] != identity or observation['authorizationReference'] != data['authorizationReference'] or
                observation['result'] != 'PASS' or timestamp(observation['observedAt']) != timestamp(check['observedAt']) or
                any(not isinstance(observation[k], str) or not observation[k].strip() for k in ('expected', 'observed')) or
                not isinstance(observation['evidence'], list) or not observation['evidence']):
            raise ValueError('Target observation identity or evidence mismatch')
        for reference in observation['evidence']:
            if set(reference) != {'path', 'sha256'}:
                raise ValueError('Invalid target observation artifact')
            verify_artifact(root, reference)
    if seen != REQUIRED[gate]:
        raise ValueError('Incomplete target check inventory')
    # Existing submission validators verify their own subordinate artifacts.
    if gate in ('cursor-target', 'proxy-target', 'clock-target', 'security-target'):
        if 'security-manifest' not in attachments:
            raise ValueError('Security handoff manifest required')
        manifest = attachments['security-manifest']
        if manifest.name != 'manifest.json':
            raise ValueError('Security handoff manifest must be named manifest.json')
        command = ['pwsh', '-NoProfile', '-File', str(ROOT / 'ops/closure/Test-SecurityHandoff.ps1'),
                   '-Directory', str(manifest.parent), '-ExpectedEnvironmentId', environment]
        run_validator(command)
        security = load(manifest)
        if security.get('environmentId') != environment or any(timestamp(c['observedAt']) > observed for c in security['criteria']):
            raise ValueError('Security handoff identity or time mismatch')
        if gate == 'security-target':
            if 'security-review' not in attachments:
                raise ValueError('Security review required')
            spec = importlib.util.spec_from_file_location('security_review', ROOT / 'ops/closure/validate-security-review.py')
            module = importlib.util.module_from_spec(spec)
            spec.loader.exec_module(module)
            module.validate(attachments['security-review'], environment)
            if timestamp(load(attachments['security-review'])['observedAt']) > observed:
                raise ValueError('Security review observation is future')
    if gate == 'resource-target':
        if required_active_users is not None:
            if 'concurrency-profile' not in attachments:
                raise ValueError('Measured active-user workflow profile required')
            from capacity_profile import validate as validate_capacity
            validate_capacity(root, attachments['concurrency-profile'], identity, environment, authorization,
                              observed, required_active_users)
        if 'resource-manifest' not in attachments:
            raise ValueError('Resource manifest required')
        spec = importlib.util.spec_from_file_location('resource_validator', ROOT / 'ops/closure-resource/validate.py')
        module = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(module)
        module.validate(attachments['resource-manifest'])
        resource = load(attachments['resource-manifest'])
        module.validate_target_binding(resource, identity, authorization)
        if resource['environmentId'] != environment or timestamp(resource['observedAt']) > observed:
            raise ValueError('Resource environment or time mismatch')
        if not any((root / a['path']).resolve() == attachments['resource-manifest'] for a in artifacts):
            raise ValueError('Signed resource manifest reference required')
    if gate == 'migration-target':
        if 'migration-report' not in attachments or 'backup-report' not in attachments:
            raise ValueError('Migration report and backup required')
        from operations import migrations
        catalog = load(ROOT / 'ops/readiness/migrations.json')
        migrations(ROOT, catalog)
        backup = load(attachments['backup-report'])
        if (set(backup) != {'schemaVersion', 'environmentId', 'sourceIdentity', 'authorizationReference',
                            'observedAt', 'backupSha256', 'integrityVerified'} or backup['schemaVersion'] != 1 or
                backup['environmentId'] != environment or backup['sourceIdentity'] != identity or
                backup['authorizationReference'] != authorization or timestamp(backup['observedAt']) > observed or
                backup['integrityVerified'] is not True):
            raise ValueError('Backup integrity report mismatch')
        validate_migration_report(load(attachments['migration-report']), catalog, backup['backupSha256'],
                                  identity, environment, authorization, observed)
    if gate == 'deployment-configuration':
        if 'redacted-config' not in attachments:
            raise ValueError('Redacted configuration required')
        config = load(attachments['redacted-config'])
        if config.get('environmentId') != environment:
            raise ValueError('Configuration environment mismatch')
        run_validator(['pwsh', '-NoProfile', '-File', str(ROOT / 'ops/security/Test-RedactedSecurityConfiguration.ps1'),
                       '-Path', str(attachments['redacted-config'])])
    if gate in ('recovery-target', 'rollback-target'):
        if 'recovery-manifest' not in attachments:
            raise ValueError('Recovery manifest required')
        manifest = attachments['recovery-manifest']
        command = ['pwsh', '-NoProfile', '-File', str(ROOT / 'ops/recovery/Test-RecoveryEvidence.ps1'), '-ManifestPath', str(manifest)]
        run_validator(command)
        recovery = load(manifest)
        if recovery['authorizationReference'] != data['authorizationReference'] or timestamp(recovery['finishedUtc']) > observed:
            raise ValueError('Recovery authorization or time mismatch')
        if gate == 'rollback-target':
            if 'rollback-report' not in attachments:
                raise ValueError('Rollback review required')
            report = load(attachments['rollback-report'])
            if (set(report) != {'schemaVersion', 'environmentId', 'sourceIdentity', 'authorizationReference',
                                'observedAt', 'backupSha256', 'migrationCatalogSha256', 'irreversibleReviewed',
                                'rollbackVerified', 'cleanupVerified'} or report['schemaVersion'] != 1 or
                    report['environmentId'] != environment or report['sourceIdentity'] != identity or
                    report['authorizationReference'] != authorization or timestamp(report['observedAt']) > observed or
                    report['backupSha256'] != recovery['backupSha256'] or
                    report['migrationCatalogSha256'] != sha(ROOT / 'ops/readiness/migrations.json') or
                    any(report[k] is not True for k in ('irreversibleReviewed', 'rollbackVerified', 'cleanupVerified'))):
                raise ValueError('Rollback review mismatch')
    return True
