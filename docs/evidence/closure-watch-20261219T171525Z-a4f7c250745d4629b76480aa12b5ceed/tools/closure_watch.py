"""Run an offline, append-only closure watch. Never contacts an environment."""
import argparse
import collections
import datetime as dt
import hashlib
import json
from pathlib import Path
import re
import shutil
import subprocess
import sys
import uuid

from inspect_submission import ROOT, HEX, digest, inspect, read_json, requests, bundle_file
from current_baseline import resolve as resolve_baseline
from verify_package import verify as verify_preparation
from run_checks import history
from scoped_evaluation import scoped_evaluate
from inspect_accessibility import inspect_accessibility
from evaluate import source_identity, registry_identity, trusted_records, safe, EXPECTED, evaluate, timestamp, verify_artifact
from automation_identity import automation_identity

CAMPAIGN, MANIFEST_PIN, BASELINE_SOURCE = resolve_baseline()

PREPARATIONS = {
    'operational-closure-readiness-20261219T1519Z': '737d4b4722f089aeda7699139b6ae06f2023b15c4f00e44d95f33c91600e7453',
    'operational-closure-readiness-20261219T1521Z': '19b24ae0f186d20e5128dcf4339328aa3dfdf6a1705505a60ef7d4821fabd913',
    'operational-closure-readiness-20261219T1523Z': 'f3d636e1c66afcf8102ef0aedd12be9b20dfa616f219cec2c4274cbd7078eeba',
}
INBOXES = ('docs/intake/submissions', '.local/closure-intake')
ACCESS_INBOXES = ('docs/intake/accessibility', '.local/accessibility-intake')
TOOLS = ('closure_watch.py', 'scoped_evaluation.py', 'inspect_accessibility.py', 'verify_watch.py')
PROCEDURE_CHECKS = [
    ('intake', ['python', '-B', '-m', 'unittest', 'discover', '-s', 'ops/external-intake', '-p', 'test_*.py']),
    ('target', ['python', '-B', '-m', 'unittest', 'discover', '-s', 'ops/readiness', '-p', 'test_target_submission.py']),
    ('evaluator', ['python', '-B', '-m', 'unittest', 'discover', '-s', 'ops/readiness', '-p', 'test_evaluate.py']),
    ('resource', ['python', '-B', '-m', 'unittest', 'discover', '-s', 'ops/closure-resource', '-p', 'test_*.py']),
    ('handoff', ['pwsh', '-NoProfile', '-File', 'ops/closure/Test-SecurityHandoff.Tests.ps1']),
    ('security', ['pwsh', '-NoProfile', '-File', 'ops/security/Test-TargetSecurityEvidence.Tests.ps1']),
    ('configuration', ['pwsh', '-NoProfile', '-File', 'ops/security/Test-RedactedSecurityConfiguration.Tests.ps1']),
    ('recovery', ['pwsh', '-NoProfile', '-File', 'ops/recovery/Test-RecoveryEvidence.Tests.ps1']),
    ('migration-catalog', ['python', '-B', 'ops/readiness/verify_migrations.py']),
]


class Unauthenticated(ValueError):
    pass


def intake_tools():
    return sorted(p for p in Path(__file__).parent.glob('*.py') if not p.name.startswith('test_'))


def intake_identity():
    lines = [p.name + ' ' + digest(p) for p in intake_tools()]
    return 'intake-sha256:' + hashlib.sha256(('\n'.join(lines) + '\n').encode()).hexdigest()


def write(path, data):
    with path.open('x', encoding='utf-8') as stream:
        json.dump(data, stream, indent=2, ensure_ascii=False, allow_nan=False)
        stream.write('\n')


def discover(root=ROOT, inboxes=INBOXES):
    found = []
    for name in inboxes:
        inbox = root / name
        if not inbox.exists():
            continue
        if inbox.resolve() != inbox or not inbox.is_dir():
            raise ValueError('Intake inbox must be a real directory')
        for child in sorted(inbox.iterdir()):
            if child.is_symlink() or child.resolve() != child:
                raise ValueError('Linked intake entry')
            if not child.is_dir():
                raise ValueError('Intake inbox entries must be bundle directories')
            if child.is_dir():
                # Every directory in the designated inbox is a candidate.
                found.append(child.relative_to(root).as_posix())
    return sorted(found)


def discover_local_records():
    """Inventory possible records in approved project documentation without trusting them."""
    found, unreadable = [], []
    for folder in ('docs/closure', 'docs/MVR-VIS-02', 'docs/evidence', 'ops/readiness'):
        for path in sorted((ROOT / folder).rglob('*.json')):
            if path.resolve() != path or any(p.name.startswith('closure-watch-') for p in path.parents):
                continue
            try:
                value = read_json(path)
            except (ValueError, OSError, UnicodeError):
                unreadable.append(path.relative_to(ROOT).as_posix())
                continue
            if not isinstance(value, dict):
                continue
            category = None
            if all(value.get(k) for k in ('signature', 'keyId', 'authorityIdentity', 'gate')):
                category = 'POSSIBLE_SIGNED_RECORD'
            elif value.get('schemaVersion') == 2 and isinstance(value.get('keys'), list) and isinstance(value.get('records'), list):
                category = 'POSSIBLE_TRUST_POLICY'
            elif value.get('sessionUtc') and value.get('scenarios') and value.get('criteria'):
                category = 'POSSIBLE_MANUAL_ACCESSIBILITY'
            elif value.get('authorityIdentity') and value.get('disposition') and value.get('gate'):
                category = 'POSSIBLE_OWNER_DISPOSITION'
            if category:
                found.append(dict(path=path.relative_to(ROOT).as_posix(), category=category))
    return dict(scope=['docs/closure', 'docs/MVR-VIS-02', 'docs/evidence', 'ops/readiness'],
                candidates=found, unreadableJson=unreadable,
                note='Inventory only. Historical records, fixtures and unsigned drafts require custodian review.')


def pinned_policy(path, pin, identity):
    if not path and not pin:
        return {}
    if not path or not pin or not HEX.fullmatch(pin):
        raise ValueError('An independently pinned intake policy is required')
    file = safe(ROOT, path)
    if digest(file) != pin:
        raise ValueError('Intake policy pin mismatch')
    policy = read_json(file)
    if (not {'schemaVersion', 'sourceIdentity', 'submissions'} <= set(policy) or
            not set(policy) <= {'schemaVersion', 'sourceIdentity', 'submissions', 'accessibilitySubmissions'} or
            policy['schemaVersion'] != 1 or policy['sourceIdentity'] != identity):
        raise ValueError('Intake policy source or schema mismatch')
    entries = {}
    for item in policy['submissions']:
        if set(item) != {'bundle', 'manifestSha256', 'environmentId', 'authorizationReference'}:
            raise ValueError('Invalid intake policy entry')
        name = item['bundle']
        if (not isinstance(name, str) or '\\' in name or
                not any(name.startswith(inbox + '/') and '/' not in name[len(inbox)+1:] for inbox in INBOXES) or
                name.rsplit('/', 1)[-1] in ('', '.', '..') or name in entries or
                not isinstance(item['manifestSha256'], str) or not HEX.fullmatch(item['manifestSha256'])):
            raise ValueError('Invalid or duplicate policy bundle')
        entries[name] = item
    return entries


def accessibility_policy(path):
    if not path:
        return {}
    entries = {}
    for item in read_json(safe(ROOT, path)).get('accessibilitySubmissions', []):
        if set(item) != {'bundle', 'manifestSha256', 'environmentId', 'authorizationReference'}:
            raise ValueError('Invalid accessibility policy entry')
        name = item['bundle']
        if (not isinstance(name, str) or '\\' in name or name in entries or
                not any(name.startswith(i + '/') and '/' not in name[len(i)+1:] for i in ACCESS_INBOXES) or
                name.rsplit('/', 1)[-1] in ('', '.', '..') or not HEX.fullmatch(item['manifestSha256'])):
            raise ValueError('Invalid accessibility policy bundle')
        entries[name] = item
    return entries


def attestation_for(path, trusted, allow_copy=False):
    record = read_json(path)
    record_id = record.get('id')
    if record_id not in trusted:
        raise Unauthenticated('Attestation is absent from the independently pinned trust policy')
    signed, entry = trusted[record_id]
    if (signed != record or entry['sha256'] != digest(path) or
            (not allow_copy and entry['path'] != path.relative_to(ROOT).as_posix())):
        raise ValueError('Attestation reference mismatch')
    return signed


def evidence_record(bundle, envelope, trusted, allowed, identity, registry_sha):
    roles = {a['role']: bundle_file(bundle, a['path']) for a in envelope['artifacts']}
    gate = envelope['gate']
    kind = requests()[gate]['kind']
    if kind == 'provenance':
        path = roles['historical-snapshot']
        if 'custody-record' not in roles:
            raise ValueError('Historical custody record required')
        custody = read_json(roles['custody-record'])
        if (custody.get('sourceIdentity') != identity or custody.get('authorityReference') != envelope['authorityReference']
                or custody.get('historicalSha256') != digest(path) or not custody.get('custodyReference')):
            raise ValueError('Historical custody binding mismatch')
        return dict(id='history-' + envelope['evidenceId'], gate=gate, scope=kind, status='PASS_LOCAL',
                    provenance='current', verifiedAt=envelope['receivedAt'], sourceIdentity=identity,
                    artifacts=[dict(path=path.relative_to(ROOT).as_posix(), sha256=digest(path))])
    if kind == 'resource-policy':
        target = attestation_for(roles['target-attestation'], trusted, allow_copy=True)
        owner = attestation_for(roles['limit-attestation'], trusted, allow_copy=True)
        if (target.get('gate') != 'resource-target' or owner.get('gate') != 'od07-owner' or
                target.get('sourceIdentity') != identity or owner.get('sourceIdentity') != identity or
                target.get('registrySha256') != registry_sha or owner.get('registrySha256') != registry_sha or
                owner.get('authorityReference') != envelope['authorityReference'] or
                target.get('environmentId') != envelope['environmentId'] or
                target.get('authorizationReference') != envelope['authorizationReference']):
            raise ValueError('Resource authority binding mismatch')
        paths = [roles['resource-manifest'], roles['approved-limits']]
        artifacts = [dict(path=p.relative_to(ROOT).as_posix(), sha256=digest(p)) for p in paths]
        return dict(id='comparison-' + envelope['evidenceId'], gate=gate, scope=kind, status='PASS_TARGET',
                    provenance='current', verifiedAt=envelope['receivedAt'], sourceIdentity=identity,
                    artifacts=artifacts, manifest=artifacts[0]['path'], limits=artifacts[1]['path'],
                    targetAttestation=target['id'], limitAttestation=owner['id'])
    signed = attestation_for(roles['signed-attestation'], trusted)
    if (signed.get('gate') != gate or signed.get('kind') != kind or signed.get('sourceIdentity') != identity or
            signed.get('registrySha256') != registry_sha):
        raise ValueError('Signed attestation scope mismatch')
    if kind == 'target' and (signed.get('environmentId') != envelope['environmentId'] or
                             signed.get('authorizationReference') != envelope['authorizationReference']):
        raise ValueError('Signed target authorization mismatch')
    artifacts = signed.get('evidence')
    if not isinstance(artifacts, list) or not artifacts:
        raise ValueError('Signed evidence references required')
    for item in artifacts:
        if set(item) != {'path', 'sha256'}:
            raise ValueError('Invalid signed artifact reference')
        path = safe(ROOT, item['path'])
        if not any(path.is_relative_to(folder) for folder in allowed) or digest(path) != item['sha256']:
            raise ValueError('Signed evidence outside validated scope or changed')
    if kind == 'target' and artifacts[0]['path'] != roles['target-submission'].relative_to(ROOT).as_posix():
        raise ValueError('Target submission must be the first signed artifact')
    if kind == 'target':
        submission = read_json(roles['target-submission'])
        for attachment in submission.get('attachments', []):
            path = safe(ROOT, attachment['path'])
            if not any(path.is_relative_to(folder) for folder in allowed) or digest(path) != attachment['sha256']:
                raise ValueError('Target attachment outside validated scope or changed')
            if path.suffix.lower() == '.json':
                value = read_json(path)
                if isinstance(value, dict) and 'checkId' in value:
                    for reference in value.get('evidence', []):
                        item = safe(ROOT, reference['path'])
                        if not any(item.is_relative_to(folder) for folder in allowed) or digest(item) != reference['sha256']:
                            raise ValueError('Target observation evidence outside validated scope or changed')
    return dict(id=signed['id'], gate=gate, scope=kind, status=EXPECTED[kind], provenance='current',
                verifiedAt=signed['verifiedAt'], sourceIdentity=identity, artifacts=artifacts,
                **({'environmentId': envelope['environmentId']} if kind == 'target' else {}))


def verify_baseline(identity, out):
    """Verify sealed bytes and replay the original evaluation at its recorded time."""
    manifest = CAMPAIGN / 'manifest.json'
    if digest(manifest) != MANIFEST_PIN:
        raise ValueError('Canonical manifest pin mismatch')
    data = read_json(manifest)
    if data['sourceIdentity'] != identity:
        raise ValueError('Canonical source identity changed')
    files = {verify_artifact(ROOT, item) for item in data['artifacts']}
    if len(files) != len(data['artifacts']) or files != {p for p in CAMPAIGN.rglob('*') if p.is_file() and p != manifest}:
        raise ValueError('Canonical inventory mismatch')
    recorded = read_json(CAMPAIGN / 'evaluation/evaluation.json')
    registry = read_json(ROOT / 'ops/readiness/requirements.json')
    if registry_identity(registry) != recorded['registrySha256']:
        raise ValueError('Governing registry differs from canonical baseline')
    run_path = (CAMPAIGN / 'regression-run.json').relative_to(ROOT).as_posix()
    replay = evaluate(ROOT, registry, read_json(CAMPAIGN / 'local-evidence.json'), identity,
                      timestamp(recorded['evaluatedAt']), local_run=run_path)
    if len(replay) != 43 or replay != recorded['gates'] or recorded['release'] != 'BLOCKED':
        raise ValueError('Canonical gate replay mismatch')
    # The full verifier also compares the historical provenance search to a
    # live workspace search. A genuine new historical snapshot can change
    # that search. Keep the sealed audit intact and report this distinction.
    sys.path.insert(0, str(ROOT / 'ops/readiness'))
    from audit_paper_history import audit
    live_audit_matches = audit() == read_json(CAMPAIGN / 'paper-history.json')
    if live_audit_matches:
        check = subprocess.run([sys.executable, '-B', 'ops/readiness/verify_evidence.py', '--manifest',
                                manifest.relative_to(ROOT).as_posix()], cwd=ROOT,
                               stdout=subprocess.PIPE, stderr=subprocess.STDOUT, check=False)
        (out / 'canonical-verification.log').write_bytes(check.stdout)
        if check.returncode:
            raise ValueError('Canonical verification failed; retained output: ' + str(out))
        return 'FULL_CANONICAL_VERIFIER_AND_SEALED_REPLAY'
    (out / 'canonical-verification.log').write_text(
        'Sealed canonical inventory and historical gate replay verified.\n'
        'Live Paper provenance search differs from the sealed historical audit.\n'
        'Full canonical verifier requires equality with the historical search.\n', encoding='utf-8')
    return 'SEALED_INVENTORY_AND_HISTORICAL_REPLAY_LIVE_AUDIT_CHANGED'


def check_procedures(out):
    results = []
    (out / 'checks').mkdir()
    for name, command in PROCEDURE_CHECKS:
        command = [sys.executable if command[0] == 'python' else command[0], *command[1:]]
        result = subprocess.run(command, cwd=ROOT, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, check=False)
        log = out / 'checks' / (name + '.log')
        log.write_bytes(result.stdout)
        results.append(dict(name=name, command=command[1:] if command[0] == sys.executable else command,
                            exitCode=result.returncode, log=log.relative_to(out).as_posix()))
        if result.returncode:
            raise ValueError('Offline procedure check failed: ' + name + '. Retained output: ' + str(out))
    return results


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--output-root', type=Path, default=ROOT / 'docs/evidence')
    p.add_argument('--intake-policy')
    p.add_argument('--intake-policy-sha256')
    p.add_argument('--trust-policy')
    p.add_argument('--trust-sha256')
    p.add_argument('--verify-procedures', action='store_true', help='Run focused offline validator tests')
    args = p.parse_args()
    out_root = args.output_root.resolve()
    if out_root not in ((ROOT / 'docs/evidence').resolve(), (ROOT / '.local').resolve()):
        p.error('Output root must be docs/evidence or .local')
    now = dt.datetime.now(dt.timezone.utc)
    identity = source_identity()
    policies = pinned_policy(args.intake_policy, args.intake_policy_sha256, identity)
    access_policies = accessibility_policy(args.intake_policy)
    trust_path = safe(ROOT, args.trust_policy) if args.trust_policy else None
    trusted = trusted_records(ROOT, trust_path, args.trust_sha256)
    tooling = automation_identity()
    intake_tooling = intake_identity()
    out = out_root / ('closure-watch-' + now.strftime('%Y%m%dT%H%M%SZ') + '-' + uuid.uuid4().hex)
    out.mkdir(parents=True, exist_ok=False)
    for name, pin in PREPARATIONS.items():
        verify_preparation(ROOT / 'docs/evidence' / name / 'manifest.json', pin)
    historical = history()
    baseline_check = verify_baseline(identity, out)
    procedure_checks = check_procedures(out) if args.verify_procedures else []
    registry = read_json(ROOT / 'ops/readiness/requirements.json')
    registry_sha = registry_identity(registry)
    baseline = read_json(CAMPAIGN / 'evaluation/evaluation.json')['gates']
    base_evidence = read_json(CAMPAIGN / 'local-evidence.json')
    local_run = (CAMPAIGN / 'regression-run.json').relative_to(ROOT).as_posix()
    candidates = discover()
    local_discovery = discover_local_records()
    access_rows = []
    for name in sorted(set(discover(inboxes=ACCESS_INBOXES)) | set(access_policies)):
        entry = access_policies.get(name)
        row = dict(bundle=name, state='DISCOVERED_UNPINNED', reason='Independent authorization and pin required')
        access_rows.append(row)
        if not (ROOT / name).is_dir():
            row.update(state='MISSING', reason='Pinned accessibility bundle is absent')
        elif entry:
            try:
                result = inspect_accessibility(ROOT / name, entry['manifestSha256'], identity,
                                               entry['environmentId'], entry['authorizationReference'], now)
                row.update(state='STAGED_UNAUTHENTICATED', reason='Manual review required', **result)
                dest = out / 'accessibility-staged' / entry['manifestSha256']
                dest.parent.mkdir(exist_ok=True)
                shutil.copytree(ROOT / name, dest)
            except (ValueError, KeyError, TypeError, OSError) as error:
                row.update(state='REJECTED', reason=str(error))
    rows, valid = [], []
    for name in sorted(set(candidates) | set(policies)):
        entry = policies.get(name)
        row = dict(bundle=name, state='DISCOVERED_UNPINNED', gate=None, reason=None)
        rows.append(row)
        if name not in candidates:
            row.update(state='MISSING', reason='Pinned bundle is absent from the designated inbox')
            continue
        if not entry:
            row['reason'] = 'Independent manifest pin and environment authorization are required'
            continue
        try:
            folder = ROOT / name
            manifest = bundle_file(folder, 'manifest.json')
            envelope = read_json(manifest)
            row['gate'] = envelope.get('gate')
            inspect(folder, entry['manifestSha256'], identity, entry['environmentId'], now)
            row['manifestSha256'] = entry['manifestSha256']
            if envelope['authorizationReference'] != entry['authorizationReference']:
                raise ValueError('Execution authorization differs from pinned intake policy')
            row.update(state='STAGED_UNAUTHENTICATED', reason='Envelope and file integrity verified')
            valid.append((row, folder, envelope))
        except (ValueError, KeyError, TypeError, OSError, StopIteration) as error:
            row.update(state='REJECTED', reason=str(error))
    by_pin = {row['manifestSha256']: (row, folder, env) for row, folder, env in valid}
    superseded = set()
    for row, folder, env in valid:
        previous = env['supersedesManifestSha256']
        if previous:
            if (previous not in by_pin or by_pin[previous][2]['gate'] != env['gate'] or
                    timestamp(by_pin[previous][2]['receivedAt']) >= timestamp(env['receivedAt'])):
                row.update(state='REJECTED', reason='Superseded manifest is absent, mismatched or not older')
                continue
            superseded.add(previous)
    active = []
    for item in valid:
        row, _, _ = item
        if row['state'] == 'REJECTED':
            continue
        if row['manifestSha256'] in superseded:
            row.update(state='SUPERSEDED', reason='A newer pinned submission supersedes this version')
        else:
            active.append(item)
    counts = collections.Counter(e['gate'] for _, _, e in active)
    ids = collections.Counter(e['evidenceId'] for _, _, e in valid)
    allowed = [folder for _, folder, _ in active] + [CAMPAIGN]
    proposed = []
    for row, folder, envelope in active:
        if counts[envelope['gate']] != 1 or ids[envelope['evidenceId']] != 1:
            row.update(state='REJECTED', reason='Duplicate gate or evidence ID requires custodian resolution')
            continue
        try:
            record = evidence_record(folder, envelope, trusted, allowed, identity, registry_sha)
            if any(r['gate'] == record['gate'] for r in base_evidence['records']):
                raise ValueError('Baseline evidence already exists for gate')
            proposed.append((row, folder, envelope, record))
        except Unauthenticated as error:
            row['reason'] = str(error)
        except (ValueError, KeyError, TypeError, OSError) as error:
            row.update(state='REJECTED', reason=str(error))
    def evaluate_records(items):
        evidence = dict(base_evidence, records=base_evidence['records'] + [x[3] for x in items])
        changed = {x[3]['gate'] for x in items}
        # Existing local evidence can expire without a new submission.
        max_age = registry['localAnchor']['runMaxAgeSeconds']
        run = read_json(CAMPAIGN / 'regression-run.json')
        from evaluate import timestamp
        if (now - timestamp(run['endUtc'])).total_seconds() > max_age:
            changed |= {g['id'] for g in registry['gates'] if g['kind'] == 'local' and
                        any(r['gate'] == g['id'] for r in base_evidence['records'])}
        return scoped_evaluate(ROOT, registry, evidence, identity, now, trusted, local_run, baseline, changed)
    results, affected = evaluate_records(proposed)
    by_id = {g['id']: g for g in results}
    accepted = []
    for item in proposed:
        row, folder, envelope, record = item
        result = by_id[record['gate']]
        if result['status'] == 'FAILED':
            row.update(state='REJECTED', reason='; '.join(result['checks']))
        else:
            row.update(state='AUTHENTICATED' if envelope['gate'] != 'paper-history' else 'HASH_VERIFIED_PROVENANCE',
                       reason=result['status'])
            accepted.append(item)
    if len(accepted) != len(proposed):
        results, affected = evaluate_records(accepted)
    for row, folder, envelope in valid:
        if row['state'] == 'REJECTED':
            continue
        bucket = {'AUTHENTICATED': 'authenticated', 'HASH_VERIFIED_PROVENANCE': 'provenance',
                  'SUPERSEDED': 'superseded', 'STAGED_UNAUTHENTICATED': 'unauthenticated'}[row['state']]
        dest = out / 'submissions' / bucket / envelope['evidenceId']
        dest.parent.mkdir(parents=True, exist_ok=True)
        if dest.exists():
            raise ValueError('Duplicate evidence ID')
        shutil.copytree(folder, dest)
        row['packagePath'] = dest.relative_to(out).as_posix()
    if source_identity() != identity or automation_identity() != tooling or intake_identity() != intake_tooling:
        raise ValueError('Source or governing automation changed during watch')
    old = {g['id']: g['status'] for g in baseline}
    transitions = [dict(gate=g['id'], before=old[g['id']], after=g['status'])
                   for g in results if old[g['id']] != g['status']]
    release = 'FAILED' if any(g['status'] == 'FAILED' for g in results) else (
        'READY_FOR_AUTHORIZED_RELEASE' if next(g for g in results if g['id'] == 'release')['status'] == 'PASS_OWNER_APPROVED' else 'BLOCKED')
    request_index = requests()
    report = dict(schemaVersion=1, observedAt=now.isoformat(), sourceIdentity=identity,
                  automationIdentity=tooling, canonicalManifestSha256=MANIFEST_PIN,
                  intakeIdentity=intake_tooling,
                  canonicalManifestPath=(CAMPAIGN / 'manifest.json').relative_to(ROOT).as_posix(),
                  canonicalVerification=baseline_check,
                  offlineProcedureChecks=procedure_checks,
                  preparationManifests=PREPARATIONS, historicalInventories=historical,
                  intakePolicySha256=args.intake_policy_sha256, trustPolicySha256=args.trust_sha256,
                  discoveryScope=list(INBOXES), submissions=rows, reevaluatedGates=affected,
                  localRecordDiscovery=local_discovery,
                  accessibilityDiscoveryScope=list(ACCESS_INBOXES), accessibilitySubmissions=access_rows,
                  remainingRequests=[dict(gate=g['id'], status=g['status'], closure=g['closure'])
                                     for g in results if g['id'] in request_index and g['closure']],
                  transitions=transitions, gates=results, release=release, targetOperations=0)
    write(out / 'report.json', report)
    counts_by_status = collections.Counter(g['status'] for g in results)
    summary = '\n'.join('- ' + status + ' ' + str(count) for status, count in sorted(counts_by_status.items()))
    (out / 'report.md').write_text('# V1 closure watch\n\nObserved ' + now.isoformat() +
        '\n\nRelease ' + release + '\n\n## Dispositions\n\n' + summary +
        '\n\n## Intake\n\nGate bundles ' + str(len(rows)) + '. Accessibility bundles ' + str(len(access_rows)) +
        '. Gate transitions ' + str(len(transitions)) + '. Target operations 0.\n\n' +
        '\n'.join('- ' + r['bundle'] + ' — ' + r['state'] + '. ' + str(r['reason']) for r in rows + access_rows) +
        '\n\n## Gates\n\n' +
        '\n'.join('- ' + g['id'] + ' — ' + g['status'] + ('. ' + g['closure'] if g['closure'] else '') for g in results) + '\n',
        encoding='utf-8')
    (out / 'tools').mkdir()
    for tool in intake_tools():
        shutil.copyfile(tool, out / 'tools' / tool.name)
    files = [dict(path=f.relative_to(out).as_posix(), bytes=f.stat().st_size, sha256=digest(f))
             for f in sorted(out.rglob('*')) if f.is_file()]
    write(out / 'manifest.json', dict(schemaVersion=1, scope='offline-closure-watch',
          sourceIdentity=identity, createdAt=now.isoformat(), artifacts=files))
    print(json.dumps(dict(package=out.relative_to(ROOT).as_posix(), manifestSha256=digest(out / 'manifest.json'),
                          submissions=len(rows), transitions=len(transitions), release=release), indent=2))


if __name__ == '__main__':
    try:
        main()
    except (ValueError, KeyError, TypeError, OSError, StopIteration) as error:
        print('Closure watch failed:', error, file=sys.stderr)
        raise SystemExit(1)
