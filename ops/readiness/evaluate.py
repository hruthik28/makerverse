"""Evaluate V1 evidence offline. This program never authorizes or deploys anything."""
import argparse
import base64
import binascii
import datetime as dt
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess

ROOT = Path(__file__).resolve().parents[2]
STATES = {'PASS_LOCAL', 'PASS_TARGET', 'PASS_OWNER_APPROVED', 'IMPLEMENTED_UNVERIFIED',
          'BLOCKED_EXTERNAL_EVIDENCE', 'BLOCKED_OWNER_DECISION', 'NOT_AUTHORIZED',
          'NOT_SATISFIED', 'NOT_APPLICABLE', 'FAILED'}
SUCCESS = {'PASS_LOCAL', 'PASS_TARGET', 'PASS_OWNER_APPROVED', 'NOT_APPLICABLE'}
EXPECTED = {'local': 'PASS_LOCAL', 'target': 'PASS_TARGET', 'owner': 'PASS_OWNER_APPROVED',
            'authorization': 'PASS_OWNER_APPROVED', 'applicability': 'NOT_APPLICABLE',
            'provenance': 'PASS_OWNER_APPROVED', 'resource-policy': 'PASS_TARGET'}
SUCCESS = SUCCESS | {'NOT_APPLICABLE'}
BROWSER_RESULT = re.compile(r'\b(\d+) passed \(([\d.]+(?:ms|s|m)(?: [\d.]+s)?)\)')


def signing_bytes(record):
    """UTF-8 compact sorted JSON, excluding only the signature value."""
    return json.dumps({k: v for k, v in record.items() if k != 'signature'},
                      sort_keys=True, separators=(',', ':'), ensure_ascii=False, allow_nan=False).encode('utf-8')


def verify_signature(record, key):
    """Verify RSASSA-PKCS1-v1_5 with SHA-256 using a pinned public key."""
    if (set(key) - {'roles'} != {'keyId', 'modulusHex', 'exponent', 'authorityIdentity', 'kinds', 'gates'} or
            not isinstance(key['modulusHex'], str) or
            not re.fullmatch(r'[0-9a-f]{512,2048}', key['modulusHex']) or
            key['exponent'] != 65537 or not isinstance(key['kinds'], list) or
            not isinstance(key['gates'], list) or not key['kinds'] or not key['gates'] or
            any(not isinstance(v, str) or not v.strip() for v in key['kinds'] + key['gates']) or
            not key['authorityIdentity'] or record.get('authorityIdentity') != key['authorityIdentity'] or
            record.get('kind') not in key['kinds'] or record.get('gate') not in key['gates']):
        raise ValueError('Public key scope mismatch')
    n = int(key['modulusHex'], 16)
    if n.bit_length() < 2048 or n % 2 != 1:
        raise ValueError('Invalid RSA modulus')
    try:
        signature = base64.b64decode(record['signature'], validate=True)
    except (ValueError, TypeError, KeyError, binascii.Error) as error:
        raise ValueError('Invalid authority signature encoding') from error
    size = (n.bit_length() + 7) // 8
    if len(signature) != size or int.from_bytes(signature, 'big') >= n:
        raise ValueError('Invalid authority signature size')
    encoded = pow(int.from_bytes(signature, 'big'), 65537, n).to_bytes(size, 'big')
    digest_info = bytes.fromhex('3031300d060960864801650304020105000420') + hashlib.sha256(signing_bytes(record)).digest()
    expected = b'\x00\x01' + b'\xff' * (size - len(digest_info) - 3) + b'\x00' + digest_info
    import hmac
    if not hmac.compare_digest(encoded, expected):
        raise ValueError('Invalid authority signature')


def unique(pairs):
    result = {}
    for k, v in pairs:
        if k in result:
            raise ValueError('Duplicate JSON field: ' + k)
        result[k] = v
    return result


def load(path):
    return json.loads(path.read_text(encoding='utf-8-sig'), object_pairs_hook=unique,
                      parse_constant=lambda _: (_ for _ in ()).throw(ValueError('Invalid number')))


def load_verified(path, digest):
    """Parse exactly the bytes whose digest was checked, even if the path changes."""
    data = path.read_bytes()
    if hashlib.sha256(data).hexdigest() != digest:
        raise ValueError('Verified JSON digest mismatch')
    return json.loads(data.decode('utf-8-sig'), object_pairs_hook=unique,
                      parse_constant=lambda _: (_ for _ in ()).throw(ValueError('Invalid number')))


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def registry_identity(registry):
    canonical = json.dumps(registry, sort_keys=True, separators=(',', ':'), ensure_ascii=False).encode('utf-8')
    return hashlib.sha256(canonical).hexdigest()


def safe(root, name):
    if not isinstance(name, str) or Path(name).is_absolute() or '..' in Path(name).parts or '\\' in name:
        raise ValueError('Invalid artifact path')
    path = (root / name).resolve()
    if not path.is_relative_to(root.resolve()) or not path.is_file():
        raise ValueError('Missing or external artifact: ' + name)
    return path


def timestamp(value):
    if not isinstance(value, str):
        raise ValueError('Timestamp required')
    result = dt.datetime.fromisoformat(value.replace('Z', '+00:00'))
    if result.tzinfo is None:
        raise ValueError('Timezone required')
    return result.astimezone(dt.timezone.utc)


def verify_artifact(root, entry):
    path = safe(root, entry['path'])
    if not re.fullmatch('[0-9a-f]{64}', entry['sha256']) or sha(path) != entry['sha256']:
        raise ValueError('Artifact hash mismatch: ' + entry['path'])
    return path


def source_identity(root=ROOT):
    paths = []
    for folder in ('backend/src', 'frontend/src', 'frontend/tests'):
        paths.extend(p.relative_to(root).as_posix() for p in (root / folder).rglob('*') if p.is_file())
    paths.extend(p for p in ('backend/pom.xml', 'frontend/package.json', 'frontend/package-lock.json',
                 'frontend/vite.config.ts', 'frontend/playwright.config.ts', 'frontend/tsconfig.json',
                 'frontend/tsconfig.app.json', 'frontend/tsconfig.node.json', 'compose.yaml') if (root / p).is_file())
    lines = [p + ' ' + sha(root / p).upper() for p in sorted(paths)]
    return 'source-set-sha256:' + hashlib.sha256(('\n'.join(lines) + '\n').encode()).hexdigest()


def read_managed_trust_pin():
    """Read the independently provisioned, administrator-controlled pin.

    Absence or unverifiable permissions must never fall back to a caller's pin.
    Provisioning this file is an external security-owner operation.
    """
    if os.name == 'nt':
        import ctypes
        folder = ctypes.create_unicode_buffer(32768)
        if ctypes.windll.shell32.SHGetFolderPathW(None, 0x23, None, 0, folder) != 0:
            raise ValueError('System common-data location unavailable')
        base = Path(folder.value)
        path = base / 'MAKERVERSE' / 'trust-policy.sha256'
        if not path.is_absolute() or not path.is_file() or path.resolve() != path.absolute():
            raise ValueError('Managed trust pin unavailable')
        script = r"""
$ErrorActionPreference = 'Stop'
$trusted = @('S-1-5-18', 'S-1-5-32-544')
$rights = [System.Security.AccessControl.FileSystemRights]::Write -bor
          [System.Security.AccessControl.FileSystemRights]::Delete -bor
          [System.Security.AccessControl.FileSystemRights]::ChangePermissions -bor
          [System.Security.AccessControl.FileSystemRights]::TakeOwnership -bor
          [System.Security.AccessControl.FileSystemRights]::DeleteSubdirectoriesAndFiles
$file = $env:MAKERVERSE_PIN_CHECK_PATH
$parent = [System.IO.Path]::GetDirectoryName($file)
foreach ($p in @($file, $parent)) {
    if ($p -eq $file) { $acl = [System.IO.File]::GetAccessControl($p) }
    else { $acl = [System.IO.Directory]::GetAccessControl($p) }
    $owner = $acl.GetOwner([System.Security.Principal.SecurityIdentifier]).Value
    if ($owner -notin $trusted) { exit 1 }
    foreach ($ace in $acl.GetAccessRules($true, $true, [System.Security.Principal.SecurityIdentifier])) {
        if ($ace.AccessControlType -eq 'Allow' -and ($ace.FileSystemRights -band $rights) -ne 0 -and
            $ace.IdentityReference.Value -notin $trusted) { exit 1 }
    }
}
"""
        system = ctypes.create_unicode_buffer(32768)
        if not ctypes.windll.kernel32.GetSystemDirectoryW(system, len(system)):
            raise ValueError('System directory unavailable')
        powershell = Path(system.value) / 'WindowsPowerShell' / 'v1.0' / 'powershell.exe'
        try:
            result = subprocess.run([str(powershell), '-NoProfile', '-NonInteractive', '-Command', script],
                                    env={**os.environ, 'MAKERVERSE_PIN_CHECK_PATH': str(path)},
                                    capture_output=True, timeout=15, check=False)
        except (OSError, subprocess.SubprocessError) as error:
            raise ValueError('Managed trust pin permissions unverified') from error
        if result.returncode:
            raise ValueError('Managed trust pin permissions unverified')
    else:
        path = Path('/etc/makerverse/trust-policy.sha256')
        for item in (path, path.parent):
            if not item.exists() or item.is_symlink():
                raise ValueError('Managed trust pin unavailable')
            info = item.stat()
            if info.st_uid != 0 or info.st_mode & 0o022:
                raise ValueError('Managed trust pin permissions unverified')
        if not path.is_file():
            raise ValueError('Managed trust pin unavailable')
    pin = path.read_text(encoding='ascii').strip()
    if not re.fullmatch('[0-9a-f]{64}', pin):
        raise ValueError('Invalid managed trust pin')
    return pin


def trusted_records(root, policy_path, pin):
    if not policy_path and not pin:
        return {}
    if not policy_path or not pin or not re.fullmatch('[0-9a-f]{64}', pin):
        raise ValueError('Trust policy and independently obtained SHA-256 required')
    if read_managed_trust_pin() != pin:
        raise ValueError('Independent managed trust pin mismatch')
    path = Path(policy_path).resolve()
    policy = load_verified(path, pin)
    if (set(policy) != {'schemaVersion', 'records', 'keys'} or policy.get('schemaVersion') != 2 or
            not isinstance(policy['records'], list) or not policy['records'] or
            not isinstance(policy['keys'], list) or not policy['keys']):
        raise ValueError('Invalid trust policy')
    keys = {}
    for key in policy['keys']:
        if not isinstance(key, dict) or not isinstance(key.get('keyId'), str) or key['keyId'] in keys:
            raise ValueError('Duplicate or invalid authority key')
        keys[key['keyId']] = key
    records = {}
    for entry in policy['records']:
        if set(entry) != {'path', 'sha256'}:
            raise ValueError('Invalid trust policy entry')
        artifact = verify_artifact(root, entry)
        record = load_verified(artifact, entry['sha256'])
        required = {'id', 'gate', 'kind', 'status', 'sourceIdentity', 'registrySha256', 'verifiedAt',
                    'authorityReference', 'authorityIdentity', 'keyId', 'signature', 'decision', 'evidence'}
        allowed = required | {'expiresAt', 'environmentId', 'environmentKind', 'authorizedAction', 'authorityIdentity',
                              'authorizationReference', 'intakeScope'}
        if record.get('kind') == 'target':
            required |= {'expiresAt', 'authorizationReference'}
        if record.get('kind') in ('owner', 'authorization'):
            required |= {'authorityIdentity'}
        if record.get('kind') == 'authorization':
            required |= {'authorizedAction'}
        if (not required <= set(record) or not set(record) <= allowed or
                any(not isinstance(record[k], str) or not record[k].strip()
                    for k in required - {'evidence'}) or
                record['kind'] not in ('target', 'owner', 'authorization') or
                record['status'] != EXPECTED[record['kind']] or
                record['decision'] != ('VERIFIED' if record['kind'] == 'target' else 'APPROVED') or
                not re.fullmatch(r'source-set-sha256:[0-9a-f]{64}', record['sourceIdentity']) or
                not re.fullmatch(r'[0-9a-f]{64}', record['registrySha256']) or
                not isinstance(record['evidence'], list) or not record['evidence']):
            raise ValueError('Malformed authority attestation')
        timestamp(record['verifiedAt'])
        if 'expiresAt' in record and timestamp(record['expiresAt']) < timestamp(record['verifiedAt']):
            raise ValueError('Invalid attestation expiry')
        if record['kind'] == 'target' and (record.get('environmentKind') != 'target' or
                not isinstance(record.get('environmentId'), str) or not record['environmentId'].strip()):
            raise ValueError('Target environment identity required')
        if record['keyId'] not in keys:
            raise ValueError('Unknown authority key')
        verify_signature(record, keys[record['keyId']])
        from authority_contracts import check_role
        contracts = load(ROOT / 'ops/readiness/authority-contracts.json')['contracts']
        role = None
        if record['gate'] == 'paper-history':
            if len(record['evidence']) < 2:
                raise ValueError('Paper custody disposition required')
            ref = record['evidence'][1]
            disposition = load_verified(safe(root, ref['path']), ref['sha256']).get('disposition')
            role = {'ORIGINAL_CUSTODY_VERIFIED': 'evidence-custodian',
                    'OWNER_EXCEPTION_APPROVED': 'product-owner'}.get(disposition)
            if not role:
                raise ValueError('Unknown Paper custody disposition')
        check_role(record, policy, contracts, role)
        for reference in record['evidence']:
            if set(reference) != {'path', 'sha256'}:
                raise ValueError('Malformed attestation evidence')
            verify_artifact(root, reference)
        if record['id'] in records:
            raise ValueError('Duplicate attestation identity')
        records[record['id']] = (record, entry)
    return records


def validate_target_authorization(root, gate, record, attestation, trusted, identity, registry_hash):
    """Require a separately signed, candidate-bound execution window."""
    reference = attestation.get('authorizationReference')
    if reference not in trusted:
        raise ValueError('Pinned target execution authorization required')
    authorization, _ = trusted[reference]
    if (authorization.get('authorityIdentity') == attestation.get('authorityIdentity')
            or authorization.get('keyId') == attestation.get('keyId')):
        raise ValueError('Independent target authorization authority required')
    if (authorization.get('gate') != gate['id'] or authorization.get('kind') != 'authorization' or
            authorization.get('authorizedAction') != gate['id'] or
            authorization.get('status') != 'PASS_OWNER_APPROVED' or authorization.get('decision') != 'APPROVED' or
            authorization.get('sourceIdentity') != identity or authorization.get('registrySha256') != registry_hash or
            authorization.get('environmentKind') != 'target' or
            authorization.get('environmentId') != attestation.get('environmentId') or
            not authorization.get('authorityIdentity') or not authorization.get('authorityReference') or
            len(authorization.get('evidence', [])) != 1 or not authorization.get('expiresAt')):
        raise ValueError('Target execution authorization scope mismatch')
    scope = load(verify_artifact(root, authorization['evidence'][0]))
    fields = {'schemaVersion', 'gate', 'sourceIdentity', 'registrySha256', 'environmentId',
              'sourceCommit', 'imageDigest', 'windowStart', 'windowEnd', 'stopConditions', 'cleanupReference'}
    if (set(scope) != fields or type(scope['schemaVersion']) is not int or scope['schemaVersion'] != 1 or
            scope['gate'] != gate['id'] or scope['sourceIdentity'] != identity or
            scope['registrySha256'] != registry_hash or scope['environmentId'] != attestation['environmentId'] or
            not isinstance(scope['sourceCommit'], str) or not re.fullmatch('[0-9a-f]{40}', scope['sourceCommit']) or
            not isinstance(scope['imageDigest'], str) or not re.fullmatch('sha256:[0-9a-f]{64}', scope['imageDigest']) or
            any(not isinstance(scope[k], str) or not scope[k].strip() for k in ('stopConditions', 'cleanupReference'))):
        raise ValueError('Invalid target execution scope')
    start, end = timestamp(scope['windowStart']), timestamp(scope['windowEnd'])
    submission = load(verify_artifact(root, record['artifacts'][0]))
    observed = timestamp(submission['observedAt'])
    if (not timestamp(authorization['verifiedAt']) <= start <= observed <= end <= timestamp(authorization['expiresAt']) or
            submission.get('authorizationReference') != reference or
            any(not start <= timestamp(c['observedAt']) <= end for c in submission['checks'])):
        raise ValueError('Target observation outside authorized window')
    identities = [a for a in submission['attachments'] if a.get('role') == 'target-identity']
    if len(identities) != 1:
        raise ValueError('Candidate target identity required')
    target = load(verify_artifact(root, identities[0]))
    if (type(target.get('schemaVersion')) is not int or target['schemaVersion'] != 1 or
            target.get('authorizationReference') != reference or
            not start <= timestamp(target['observedAt']) <= observed or
            any(target.get(k) != scope[k] for k in ('sourceIdentity', 'environmentId', 'sourceCommit', 'imageDigest'))):
        raise ValueError('Target execution candidate mismatch')


def validate_provenance(root, gate, record, trusted, identity, registry_hash, when, now):
    """Matching bytes alone cannot establish historical execution custody."""
    artifacts = record.get('artifacts', [])
    if (record.get('status') != 'PASS_OWNER_APPROVED' or len(artifacts) < 3 or
            artifacts[0]['sha256'] != gate['historicalSha256']):
        raise ValueError('Historical snapshot and signed custody disposition required')
    attestation_id = record.get('custodyAttestation')
    if attestation_id not in trusted:
        raise ValueError('Pinned custody or owner exception attestation required')
    attestation, _ = trusted[attestation_id]
    if (attestation.get('gate') != gate['id'] or attestation.get('kind') != 'owner' or
            attestation.get('status') != 'PASS_OWNER_APPROVED' or attestation.get('decision') != 'APPROVED' or
            attestation.get('sourceIdentity') != identity or attestation.get('registrySha256') != registry_hash or
            attestation.get('evidence') != artifacts or not attestation.get('authorityIdentity') or
            not attestation.get('authorityReference') or timestamp(attestation['verifiedAt']) != when or
            when > now or ('expiresAt' in attestation and timestamp(attestation['expiresAt']) < now)):
        raise ValueError('Custody attestation scope mismatch')
    snapshot = verify_artifact(root, artifacts[0]).read_bytes()
    if hashlib.sha256(snapshot).hexdigest() != artifacts[0]['sha256']:
        raise ValueError('Historical snapshot changed')
    blob = hashlib.sha1(b'blob ' + str(len(snapshot)).encode('ascii') + bytes(1) + snapshot).hexdigest()
    disposition = load_verified(safe(root, artifacts[1]['path']), artifacts[1]['sha256'])
    fields = {'schemaVersion', 'disposition', 'historicalSha256', 'gitBlob', 'sourceIdentity',
              'registrySha256', 'authorityReference', 'reviewedAt', 'registryReconciliationReference',
              'originalExecutionEvidenceSha256', 'exceptionReference'}
    if (set(disposition) != fields or type(disposition['schemaVersion']) is not int or
            disposition['schemaVersion'] != 1 or disposition['historicalSha256'] != gate['historicalSha256'] or
            disposition['gitBlob'] != blob or disposition['sourceIdentity'] != identity or
            disposition['registrySha256'] != registry_hash or
            disposition['authorityReference'] != attestation['authorityReference'] or
            timestamp(disposition['reviewedAt']) != when or
            not isinstance(disposition['registryReconciliationReference'], str) or
            not disposition['registryReconciliationReference'].strip()):
        raise ValueError('Historical custody disposition mismatch')
    if disposition['disposition'] == 'ORIGINAL_CUSTODY_VERIFIED':
        digest = disposition['originalExecutionEvidenceSha256']
        if (len(artifacts) != 4 or digest != artifacts[3]['sha256']
                or disposition['exceptionReference'] is not None):
            raise ValueError('Original execution custody evidence required')
        statement = load_verified(safe(root, artifacts[2]['path']), artifacts[2]['sha256'])
        expected = {'schemaVersion', 'kind', 'historicalSha256', 'gitBlob', 'sourceIdentity',
                    'registrySha256', 'authorityReference', 'registryReconciliationReference',
                    'originalExecutionEvidenceSha256', 'executionReference'}
        if (set(statement) != expected or statement['schemaVersion'] != 1
                or statement['kind'] != 'original-execution-custody'
                or any(statement[k] != disposition[k] for k in
                       ('historicalSha256', 'gitBlob', 'sourceIdentity', 'registrySha256',
                        'authorityReference', 'registryReconciliationReference', 'originalExecutionEvidenceSha256'))
                or not isinstance(statement['executionReference'], str) or not statement['executionReference'].strip()):
            raise ValueError('Original custody statement mismatch')
        verify_artifact(root, artifacts[3])
    elif disposition['disposition'] == 'OWNER_EXCEPTION_APPROVED':
        if (len(artifacts) != 3 or not isinstance(disposition['exceptionReference'], str) or not disposition['exceptionReference'].strip()
                or disposition['originalExecutionEvidenceSha256'] is not None):
            raise ValueError('Formal owner exception reference required')
        exception = load_verified(safe(root, artifacts[2]['path']), artifacts[2]['sha256'])
        expected = {'schemaVersion', 'kind', 'historicalSha256', 'sourceIdentity', 'registrySha256',
                    'authorityReference', 'exceptionReference', 'rationale', 'risk', 'compensatingControls'}
        if (set(exception) != expected or exception['schemaVersion'] != 1
                or exception['kind'] != 'paper-provenance-exception'
                or any(exception[k] != disposition[k] for k in
                       ('historicalSha256', 'sourceIdentity', 'registrySha256', 'authorityReference', 'exceptionReference'))
                or any(not isinstance(exception[k], str) or not exception[k].strip()
                       for k in ('rationale', 'risk', 'compensatingControls'))):
            raise ValueError('Formal exception scope mismatch')
    else:
        raise ValueError('Unrecognized custody disposition')


def evaluate(root, registry, evidence, identity, now, trusted=None, local_run=None):
    trusted = trusted or {}
    if registry.get('schemaVersion') != 1 or evidence.get('schemaVersion') != 1:
        raise ValueError('Unsupported schema')
    gates = {}
    for gate in registry['gates']:
        if gate['id'] in gates or gate['kind'] not in EXPECTED:
            raise ValueError('Duplicate gate or unknown gate kind')
        gates[gate['id']] = gate
    records = {}
    paths = {}
    for record in evidence['records']:
        if record['id'] in records or record['gate'] not in gates:
            raise ValueError('Duplicate evidence or unknown gate')
        records[record['id']] = record
        for artifact in record.get('artifacts', []):
            name = artifact['path']
            if name in paths and paths[name] != artifact['sha256']:
                raise ValueError('Conflicting artifact identity: ' + name)
            paths[name] = artifact['sha256']
    results, visiting = {}, set()

    def visit(gid):
        if gid in results:
            return results[gid]
        if gid not in gates or gid in visiting:
            raise ValueError('Unknown or cyclic dependency: ' + gid)
        visiting.add(gid)
        gate = gates[gid]
        dependencies = [visit(dep) for dep in gate.get('dependsOn', [])]
        kind = gate['kind']
        status = {'local': 'NOT_SATISFIED' if gate.get('implemented') is False else 'IMPLEMENTED_UNVERIFIED', 'target': 'BLOCKED_EXTERNAL_EVIDENCE',
                  'owner': 'BLOCKED_OWNER_DECISION', 'authorization': 'NOT_AUTHORIZED',
                  'applicability': 'IMPLEMENTED_UNVERIFIED', 'provenance': 'NOT_SATISFIED',
                  'resource-policy': 'BLOCKED_EXTERNAL_EVIDENCE'}[kind]
        if kind == 'applicability':
            decision = gate['decision']
            path = verify_artifact(root, decision)
            if decision['quote'] not in path.read_text(encoding='utf-8-sig'):
                raise ValueError('Applicability decision text missing')
            status = 'NOT_APPLICABLE'
        checks, refs = [], []
        matching = [r for r in records.values() if r['gate'] == gid]
        if len(matching) > 1:
            raise ValueError('Ambiguous gate evidence: ' + gid)
        if matching and kind == 'applicability':
            raise ValueError('Applicability is controlled by the registered decision')
        if matching and gate.get('implemented') is False:
            raise ValueError('Implementation has not been authorized and verified in the registry')
        if matching:
            r = matching[0]
            try:
                if r.get('status') not in STATES:
                    raise ValueError('Unknown evidence status')
                when = timestamp(r['verifiedAt'])
                if when > now:
                    raise ValueError('Future evidence')
                if gate.get('maxAgeSeconds') is not None and (now - when).total_seconds() > gate['maxAgeSeconds']:
                    raise ValueError('Expired evidence')
                if r.get('sourceIdentity') != identity:
                    raise ValueError('Source identity mismatch')
                if r.get('provenance') != 'current':
                    raise ValueError('Historical evidence cannot establish current acceptance')
                if not r.get('artifacts'):
                    raise ValueError('Evidence artifacts required')
                for a in r['artifacts']:
                    verify_artifact(root, a)
                    refs.append(a['path'])
                checks.append('artifact hashes, timestamp and source identity verified')
                if kind == 'provenance':
                    validate_provenance(root, gate, r, trusted, identity, registry_identity(registry), when, now)
                    checks.append('Historical bytes and independently pinned custody disposition verified')
                elif kind == 'resource-policy':
                    from evaluate_resource_limits import validate_comparison
                    if r.get('status') != 'PASS_TARGET' or r.get('scope') != kind:
                        raise ValueError('Resource policy evidence scope mismatch')
                    if r['manifest'] not in refs or r['limits'] not in refs:
                        raise ValueError('Resource policy artifacts missing')
                    violations = validate_comparison(safe(root, r['manifest']), safe(root, r['limits']),
                        trusted, r['targetAttestation'], r['limitAttestation'], identity, now,
                        registry_identity(registry))
                    if violations:
                        raise ValueError('Approved resource limits exceeded')
                    checks.append('Authenticated target measurements satisfy approved OD-07 limits')
                elif kind == 'local' and 'ciRegression' in r:
                    from ci_regression import validate
                    if r.get('scope') != 'local' or r.get('status') != 'PASS_LOCAL':
                        raise ValueError('Local evidence scope or status mismatch')
                    if (now - when).total_seconds() > registry['localAnchor']['runMaxAgeSeconds']:
                        raise ValueError('Selected CI regression is too old for current acceptance')
                    if r['ciRegression'] not in refs:
                        raise ValueError('CI regression receipt not bound')
                    run = load(safe(root, r['ciRegression']))
                    validate(root, run, identity, gate)
                    if timestamp(run['endUtc']) != when:
                        raise ValueError('CI regression timestamp mismatch')
                    checks.append('Source-bound disposable CI regression verified')
                elif kind == 'local':
                    if r.get('scope') != 'local' or r.get('status') != 'PASS_LOCAL':
                        raise ValueError('Local evidence scope or status mismatch')
                    # A successful run must be supported by its complete run record and log.
                    run = load(safe(root, r['runRecord']))
                    log = safe(root, r['log'])
                    if r['runRecord'] not in refs or r['log'] not in refs or run.get('exitCode') != 0:
                        raise ValueError('Incomplete or failed regression')
                    anchor = registry.get('localAnchor', {})
                    if local_run is None:
                        if (sha(safe(root, r['runRecord'])) != anchor.get('runSha256') or
                            sha(log) != anchor.get('logSha256') or identity != anchor.get('sourceIdentity')):
                            raise ValueError('Local evidence differs from authoritative baseline')
                    elif r['runRecord'] != local_run or not re.fullmatch(
                            r'powershell -NoProfile -ExecutionPolicy Bypass -File frontend/scripts/test-e2e\.ps1(?: -OperationalProbes)?',
                            run.get('command', '')):
                        raise ValueError('Evidence is not from the selected complete regression')
                    elif (now - when).total_seconds() > anchor['runMaxAgeSeconds']:
                        raise ValueError('Selected local regression is too old for current acceptance')
                    if run.get('sourceIdentityBeforeRun') != identity or run.get('sourceIdentityAfterRun') != identity:
                        raise ValueError('Regression source identity mismatch')
                    if timestamp(run['endUtc']) != when or timestamp(run['startUtc']) > when:
                        raise ValueError('Regression timestamp mismatch')
                    if run.get('logSha256', '').lower() != sha(log):
                        raise ValueError('Regression log mismatch')
                    content = log.read_text(encoding='utf-8-sig', errors='strict')
                    if not re.search(r'\[INFO\] Tests run: [1-9]\d*, Failures: 0, Errors: 0, Skipped: 0\s*$', content, re.M) or not BROWSER_RESULT.search(content):
                        raise ValueError('Complete backend and browser results required')
                    backend = re.findall(r'^\[INFO\] Tests run: (\d+), Failures: (\d+), Errors: (\d+), Skipped: (\d+)\s*$', content, re.M)
                    browser = BROWSER_RESULT.findall(content)
                    counts = tuple(map(int, backend[-1])) if backend else ()
                    valid_counts = (counts == tuple(anchor['backend']) if local_run is None else
                                    bool(counts) and counts[0] >= anchor['backend'][0] and counts[1:] == (0, 0, 0))
                    if (not valid_counts or not browser or
                        (int(browser[-1][0]) != anchor['browserPassed'] if local_run is None else
                         int(browser[-1][0]) < anchor['browserPassed']) or
                        re.search(r'^\s*\d+ (?:failed|skipped|flaky)\b', content, re.M)):
                        raise ValueError('Regression counts do not match baseline')
                    if local_run is not None:
                        projects = set(re.findall(r'makerverse-e2e-[0-9a-f]{32}', content))
                        if (len(projects) != 1 or
                            not re.search(r'Volume ' + re.escape(next(iter(projects))) +
                                          r'_makerverse-db Removed', content) or
                            re.search(r'Scoped E2E cleanup failed|Refusing to remove volume|Could not verify ownership of volume', content)):
                            raise ValueError('Disposable cleanup not verified')
                    for test in gate.get('tests', []):
                        if not re.search(r'Tests run: [1-9]\d*, Failures: 0, Errors: 0, Skipped: 0,.*-- in [\w.]+\.' + re.escape(test) + r'\b', content):
                            raise ValueError('Required test absent or unsuccessful: ' + test)
                    for test in gate.get('browserTests', []):
                        if not re.search(r'^\s*ok\s+\d+\s+tests[\\/]' + re.escape(test) + r':', content, re.M):
                            raise ValueError('Required browser test absent or unsuccessful: ' + test)
                    if gate.get('offlineValidation'):
                        from validate_offline import extract, validate
                        report_path = r['validationRecord']
                        if report_path not in refs:
                            raise ValueError('Focused validation record not bound')
                        report = load(safe(root, report_path))
                        validate(report)
                        if local_run is None:
                            if sha(safe(root, report_path)) != anchor['focusedSha256']:
                                raise ValueError('Focused validation differs from baseline')
                        else:
                            validator_log = r['validatorLog']
                            if validator_log not in refs or extract(safe(root, validator_log)) != report:
                                raise ValueError('Focused validation log mismatch')
                        checks.append('Complete focused validation inventory verified')
                    checks.append('complete local regression corroborated by log')
                else:
                    if r['id'] not in trusted:
                        raise ValueError('Independently pinned attestation required')
                    attestation, entry = trusted[r['id']]
                    if (attestation.get('gate') != gid or attestation.get('sourceIdentity') != identity or
                        attestation.get('registrySha256') != registry_identity(registry) or
                        attestation.get('kind') != kind or attestation.get('status') != EXPECTED[kind] or
                        attestation.get('evidence') != r['artifacts'] or not attestation.get('authorityReference') or
                        r.get('scope') != kind):
                        raise ValueError('Attestation scope or decision mismatch')
                    if kind == 'target' and (not attestation.get('environmentId') or attestation.get('environmentKind') != 'target'):
                        raise ValueError('Authentic target environment required')
                    if kind == 'target' and r.get('environmentId') != attestation.get('environmentId'):
                        raise ValueError('Target environment mismatch')
                    if timestamp(attestation['verifiedAt']) != when:
                        raise ValueError('Attestation timestamp mismatch')
                    if attestation.get('expiresAt') and timestamp(attestation['expiresAt']) < now:
                        raise ValueError('Attestation expired')
                    if kind == 'target':
                        if not attestation.get('expiresAt') or not attestation.get('authorizationReference'):
                            raise ValueError('Bounded target authorization required')
                        validate_target_authorization(root, gate, r, attestation, trusted, identity,
                                                      registry_identity(registry))
                        from target_submission import validate
                        validate(root, r['artifacts'], gid, identity, attestation['environmentId'], when, now,
                                 gate.get('maxAgeSeconds'), attestation['authorizationReference'])
                    if kind == 'target' and attestation.get('decision') != 'VERIFIED':
                        raise ValueError('Explicit target verification required')
                    if kind in ('owner', 'authorization') and attestation.get('decision') != 'APPROVED':
                        raise ValueError('Explicit approval required')
                    if kind in ('owner', 'authorization') and not attestation.get('authorityIdentity', '').strip():
                        raise ValueError('Attributable owner identity required')
                    if kind == 'authorization' and attestation.get('authorizedAction') != gid:
                        raise ValueError('Explicit scoped authorization required')
                    if gid == 'paper-owner':
                        from paper_decisions import validate_owner
                        validate_owner(root, attestation, records)
                    if gid == 'paper-activation':
                        from paper_decisions import validate_activation
                        validate_activation(root, attestation, trusted)
                    if r['status'] != EXPECTED[kind]:
                        raise ValueError('Evidence status mismatch')
                    checks.append('pinned authority attestation verified')
                status = EXPECTED[kind]
            except (ValueError, KeyError, OSError, TypeError) as error:
                status = 'FAILED'
                checks.append(str(error))
        if any(d['status'] not in SUCCESS for d in dependencies) and status in SUCCESS:
            status = 'NOT_SATISFIED'
            checks.append('Required dependencies remain unsatisfied')
        result = dict(id=gid, status=status, kind=kind, artifacts=refs, checks=checks,
                      dependencies=[dict(id=d['id'], status=d['status']) for d in dependencies],
                      closure=gate['closure'] if status not in SUCCESS else None)
        results[gid] = result
        visiting.remove(gid)
        return result

    for gid in gates:
        visit(gid)
    return [results[k] for k in sorted(results)]


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--evidence', default='ops/readiness/evidence.json')
    p.add_argument('--registry', default='ops/readiness/requirements.json')
    p.add_argument('--local-run', help='Repository-relative complete regression run record')
    p.add_argument('--trust-policy'); p.add_argument('--trust-sha256')
    p.add_argument('--output', required=True)
    args = p.parse_args()
    try:
        identity = source_identity()
        now = dt.datetime.now(dt.timezone.utc)
        registry_path = safe(ROOT, args.registry)
        results = evaluate(ROOT, load(registry_path), load(safe(ROOT, args.evidence)), identity, now,
                           trusted_records(ROOT, args.trust_policy, args.trust_sha256), args.local_run)
        release = next(r for r in results if r['id'] == 'release')
        state = 'FAILED' if any(r['status'] == 'FAILED' for r in results) else (
            'READY_FOR_AUTHORIZED_RELEASE' if release['status'] == 'PASS_OWNER_APPROVED' else 'BLOCKED')
        report = dict(schemaVersion=1, evaluatedAt=now.isoformat(), sourceIdentity=identity,
                      registrySha256=registry_identity(load(registry_path)), registryFileSha256=sha(registry_path),
                      release=state, gates=results)
        out = Path(args.output); out.mkdir(parents=True, exist_ok=False)
        (out / 'evaluation.json').write_text(json.dumps(report, indent=2) + '\n', encoding='utf-8')
        (out / 'evaluation.md').write_text('# V1 acceptance\n\n' + state + '\n\n' + '\n'.join(
            f"- {r['id']} — {r['status']}" + (f". {r['closure']}" if r['closure'] else '') for r in results) + '\n', encoding='utf-8')
        print(state)
        return 1 if state == 'FAILED' else 0 if state == 'READY_FOR_AUTHORIZED_RELEASE' else 2
    except (ValueError, KeyError, TypeError, OSError, StopIteration) as error:
        print('FAILED:', error)
        return 1


if __name__ == '__main__':
    raise SystemExit(main())
