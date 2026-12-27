"""Offline acceptance inventory. Never contacts targets or grants approval."""
import argparse
from collections import Counter
import datetime as dt
import json
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/readiness'))
sys.path.insert(0, str(ROOT / 'ops/go-campaign'))
from evaluate import evaluate, load, registry_identity, safe, source_identity, trusted_records
from evaluate_current_supplemental import evaluate_current, verify_manifest, validate_hosted
from ci_regression import validate as validate_ci
from evaluate import sha
from readiness import verify_checkout

DEFAULT = 'docs/go-current-evidence/run-51057891285/evidence.json'
SUPPLEMENT = 'docs/go-current-evidence/run-51052350250'
RECIPES = Path(__file__).with_name('recipes.json')
SUCCESS = {'PASS_LOCAL', 'PASS_TARGET', 'PASS_OWNER_APPROVED', 'NOT_APPLICABLE'}
LOCAL_CHECKS = [
    ['-m', 'unittest', 'discover', '-s', 'ops/external-acceptance', '-p', 'test_*.py'],
    ['-m', 'unittest', 'discover', '-s', 'ops/go-campaign', '-p', 'test_*.py'],
    ['-m', 'unittest', 'discover', '-s', 'ops/residual-verification', '-p', 'test_*.py'],
    ['-m', 'unittest', 'discover', '-s', 'ops/release-dependencies', '-p', 'test_*.py'],
    ['-m', 'unittest', 'discover', '-s', 'ops/readiness', '-p', 'test_*.py'],
    ['-m', 'unittest', 'discover', '-s', 'ops/external-intake', '-p', 'test_*.py'],
    ['-m', 'unittest', 'discover', '-s', 'ops/closure-resource', '-p', 'test_*.py'],
    ['-m', 'unittest', 'discover', '-s', 'ops/closure', '-p', 'test_*.py'],
    ['ops/readiness/verify_migrations.py'],
    ['ops/go-campaign/render_register.py', '--check'],
    ['ops/residual-verification/verify_residual_manifest.py'],
    ['ops/readiness/build_current_report.py', '--historical'],
    ['ops/external-acceptance/verify_visual_snapshot.py'],
]


def verify_import():
    directory = ROOT / 'docs/go-current-evidence/run-51057891285'
    provenance = load(directory / 'provenance.json')
    receipt = load(directory / 'ci-regression.json')
    if (provenance.get('schemaVersion') != 1 or provenance.get('scope') != 'reviewed-hosted-disposable-ci' or
            provenance.get('sourceCommit') != receipt['sourceCommit'] or provenance.get('runId') != receipt['runId'] or
            provenance.get('runUrl') != 'https://github.com/hruthik28/makerverse/actions/runs/' + receipt['runId'] or
            provenance.get('conclusion') != 'success' or
            provenance['receipt']['sha256'] != sha(directory / 'ci-regression.json') or
            provenance.get('jobs') != {name: 'success' for name in
                                     ('frontend', 'backend', 'packaged', 'dependencies', 'scoped-verification')} or
            provenance.get('dependencyReview') != 'SKIPPED_NOT_PULL_REQUEST' or
            set(provenance['security']) != {'image-security-evidence', 'dependency-security-evidence'} or
            any(r['status'] != 'PASSED' or r['findings'] != 0 for r in provenance['security'].values())):
        raise ValueError('Reviewed hosted receipt provenance mismatch')
    # The imported receipt describes its recorded commit, not the current checkout.
    from build_current_report import historical_validation_root
    with historical_validation_root(receipt) as historical_root:
        validate_ci(historical_root, receipt, receipt['sourceIdentity'])
    return True


def validate_recipes(registry, recipes):
    ids = {g['id'] for g in registry['gates']}
    if recipes.get('schemaVersion') != 1 or not isinstance(recipes.get('gates'), dict):
        raise ValueError('Invalid recipe registry')
    required = {g['id'] for g in registry['gates'] if g['kind'] != 'local' or
                g.get('implemented') is False or g['id'] == 'evidence-and-release'}
    if not required <= set(recipes['gates']) or not set(recipes['gates']) <= ids:
        raise ValueError('Missing or unknown acquisition recipe')
    for recipe in recipes['gates'].values():
        if set(recipe) != {'action', 'permission', 'input', 'procedure', 'evidence', 'safety', 'route'}:
            raise ValueError('Invalid acquisition recipe fields')
        if any(not isinstance(v, str) or not v.strip() for v in recipe.values()):
            raise ValueError('Empty acquisition recipe')
    return recipes['gates']


def category(gate, status):
    if status in SUCCESS:
        return 'closed'
    if status == 'FAILED':
        return 'unsatisfied'
    if gate == 'visual-owner':
        return 'manual_acceptance'
    if status == 'BLOCKED_OWNER_DECISION':
        return 'owner_decision'
    if status == 'NOT_AUTHORIZED':
        return 'authorization'
    if status == 'BLOCKED_EXTERNAL_EVIDENCE':
        return 'target_evidence'
    return 'unsatisfied'


def validation_command(gate, kind, fallback):
    if kind == 'target':
        return ('python -B ops/external-acceptance/target_intake.py inspect --evidence EVIDENCE_JSON '
                '--trust-policy TRUST_POLICY --trust-sha256 INDEPENDENT_PIN --gate ' + gate +
                ' --environment ENV_ID --authorization-reference AUTH_REF')
    if gate == 'resource-policy-comparison':
        return ('python -B ops/readiness/evaluate_resource_limits.py --manifest RESOURCE_MANIFEST '
                '--limits APPROVED_LIMITS --trust-policy TRUST_POLICY --trust-sha256 INDEPENDENT_PIN '
                '--target-attestation TARGET_ID --limit-attestation OWNER_ID')
    if gate == 'visual-owner':
        return ('python -B ops/external-acceptance/manual_package.py inspect-visual --review REVIEW_JSON '
                '--directory CAPTURE_DIRECTORY --manifest-sha256 INDEPENDENT_PIN --build-sha256 BUILD_DIGEST')
    return fallback


def report(evidence=DEFAULT, supplement=SUPPLEMENT, policy=None, pin=None, verify_github=False):
    if evidence == DEFAULT:
        verify_import()
    registry = load(ROOT / 'ops/readiness/requirements.json')
    recipes = validate_recipes(registry, load(RECIPES))
    blockers = {b['id']: b for b in load(ROOT / 'ops/readiness/blockers.json')['blockers']}
    identity = source_identity(ROOT)
    now = dt.datetime.now(dt.timezone.utc)
    trust = trusted_records(ROOT, policy, pin)
    results = evaluate(ROOT, registry, load(safe(ROOT, evidence)), identity, now, trust)
    try:
        supplemental = evaluate_current(safe(ROOT, supplement + '/manifest.json').parent,
                                        verify_github=verify_github)
        supplemental = {'status': 'VALID', 'counts': supplemental['counts'],
                        'gates': {g['id']: g['status'] for g in supplemental['gates']}}
    except (ValueError, KeyError, TypeError, OSError) as error:
        supplemental = {'status': 'INVALID_OR_STALE', 'reason': str(error), 'gates': {}}
    from governance_v2 import project
    from evaluate import registry_identity
    governed = project(dict(gates=results, registrySha256=registry_identity(registry),
                            sourceIdentity=identity, release='BLOCKED'))
    governed_by_id = {r['id']: r for r in governed['gates']}
    definitions = {g['id']: g for g in registry['gates']}
    rows = []
    for result in results:
        gid = result['id']
        gate = definitions[gid]
        blocker = blockers.get(gid, {})
        recipe = recipes.get(gid)
        status = result['status']
        rows.append({
            'gateId': gid, 'requirement': gate['requirement'], 'kind': gate['kind'],
            'originalDisposition': status,
            'governanceV2Disposition': governed_by_id[gid]['status'],
            'supplementalDisposition': supplemental['gates'].get(gid, 'UNAVAILABLE'),
            'closureStatus': category(gid, status),
            'dependencies': result['dependencies'],
            'authorityType': blocker.get('authority', 'Governing requirement owner'),
            'requiredPermission': recipe['permission'] if recipe else 'Local source-bound verification only',
            'requiredInput': recipe['input'] if recipe else 'Source-bound regression receipt',
            'externalAction': recipe['action'] if recipe else gate['closure'],
            'collectionProcedure': recipe['procedure'] if recipe else 'Run source-bound disposable regression.',
            'expectedEvidence': recipe['evidence'] if recipe else gate['closure'],
            'safetyPreconditions': recipe['safety'] if recipe else 'Disposable local environment only',
            'procedureReference': recipe['route'] if recipe else 'docs/GO_CONVERSION_CAMPAIGN.md',
            'validationCommand': validation_command(gid, gate['kind'], blocker.get(
                'command', 'python -B ops/readiness/evaluate.py --output NEW_DIRECTORY')),
            'acceptanceCommand': 'python -B ops/readiness/evaluate.py --evidence EVIDENCE_JSON --trust-policy POLICY_JSON --trust-sha256 INDEPENDENT_SHA256 --output NEW_DIRECTORY',
            'checks': result['checks'],
        })
    counts = dict(Counter(r['closureStatus'] for r in rows))
    release = governed_by_id['release']
    authorized = release['status'] == 'PASS_OWNER_APPROVED' and all(r['status'] in SUCCESS for r in governed['gates'])
    return dict(schemaVersion=1, evaluatedAt=now.isoformat(),
                sourceCommit=subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=ROOT, text=True).strip(),
                sourceIdentity=identity, registrySha256=registry_identity(registry),
                workingTreeClean=not subprocess.check_output(
                    ['git', 'status', '--porcelain', '--untracked-files=normal'], cwd=ROOT),
                originalCounts=dict(Counter(r['status'] for r in results)),
                governanceVersion=2, governancePolicySha256=governed['governancePolicySha256'],
                governanceCounts=dict(Counter(r['status'] for r in governed['gates'])),
                supplemental=supplemental, closureCounts=counts,
                productionDecision='GO' if authorized else 'NO_GO',
                releaseAuthorizationVerified=authorized, gates=rows,
                limitations=['Offline evaluation grants no authorization and performs no deployment.',
                             'Supplemental results apply only to the separately validated local snapshot.',
                             'Manual accessibility remains separate from automated local checks.'])


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--evidence', default=DEFAULT)
    p.add_argument('--supplemental-directory', default=SUPPLEMENT)
    p.add_argument('--trust-policy', type=Path)
    p.add_argument('--trust-sha256')
    p.add_argument('--verify-github', action='store_true', help='Authenticate current hosted evidence with GitHub')
    p.add_argument('--output', type=Path)
    p.add_argument('--require-clean', action='store_true')
    p.add_argument('--run-local', action='store_true')
    p.add_argument('--check-register', action='store_true')
    p.add_argument('--snapshot-integrity', action='store_true', help='Check retained bytes only, without asserting freshness')
    p.add_argument('--report-only', action='store_true', help='Return zero for an honest NO_GO report')
    p.add_argument('--monitor', action='store_true', help='Report expired snapshots without treating them as current evidence')
    args = p.parse_args()
    try:
        if args.check_register:
            validate_recipes(load(ROOT / 'ops/readiness/requirements.json'), load(RECIPES))
            print('Acquisition register covers the governing gates')
            return 0
        if args.snapshot_integrity:
            directory = safe(ROOT, args.supplemental_directory + '/manifest.json').parent
            verify_import()
            verify_manifest(directory)
            receipt = load(directory / 'ci-regression.json')
            # Verify the archived receipt against its pinned Git source and tools.
            # Current acceptance still requires the working source and tools.
            from build_current_report import historical_validation_root
            with historical_validation_root(receipt) as historical_root:
                validate_ci(historical_root, receipt, receipt['sourceIdentity'])
            validate_hosted(load(directory / 'verification.json'), receipt, sha(directory / 'ci-regression.json'))
            print('Retained snapshot integrity verified; freshness and authority remain separate')
            return 0
        if args.require_clean:
            verify_checkout(ROOT)
        if args.run_local:
            for command in LOCAL_CHECKS:
                subprocess.run([sys.executable, '-B', *command], cwd=ROOT, check=True)
        result = report(args.evidence, args.supplemental_directory, args.trust_policy, args.trust_sha256,
                        args.verify_github)
        if args.output:
            with args.output.open('x', encoding='utf-8', newline='\n') as f:
                json.dump(result, f, indent=2, ensure_ascii=True)
                f.write('\n')
        print('Production decision:', result['productionDecision'])
        print('Original:', json.dumps(result['originalCounts'], sort_keys=True))
        print('Supplemental:', result['supplemental']['status'])
        print('Closure:', json.dumps(result['closureCounts'], sort_keys=True))
        for row in result['gates']:
            if row['closureStatus'] != 'closed':
                print(row['gateId'], row['closureStatus'], '-', row['externalAction'])
        failed = [r for r in result['gates'] if r['originalDisposition'] == 'FAILED']
        stale_checks = {'Expired evidence', 'Selected CI regression is too old for current acceptance'}
        stale_only = all(r['kind'] == 'local' and set(r['checks']) & stale_checks and
                         set(r['checks']) <= stale_checks | {'artifact hashes, timestamp and source identity verified'}
                         for r in failed)
        supplemental_valid = result['supplemental']['status'] == 'VALID'
        expired_snapshot = result['supplemental'].get('reason') == 'CI receipt expired'
        if args.monitor and expired_snapshot and stale_only and result['productionDecision'] == 'NO_GO':
            print('Snapshot expired. Fresh independently verified evidence is required.')
            return 0
        # A changed checkout cannot inherit acceptance from an older snapshot.
        # Monitor mode may report that expected condition after verifying the
        # archived bytes and their pinned source, without promoting any gate.
        source_changed = result['supplemental'].get('reason') == 'CI source or tooling identity mismatch'
        mismatch_checks = {'Source identity mismatch', 'Expired evidence',
                           'Selected CI regression is too old for current acceptance'}
        mismatch_only = bool(failed) and all(r['kind'] == 'local' and
            set(r['checks']) & mismatch_checks and
            set(r['checks']) <= mismatch_checks | {'artifact hashes, timestamp and source identity verified'}
            for r in failed)
        if args.monitor and source_changed and mismatch_only and result['productionDecision'] == 'NO_GO':
            directory = safe(ROOT, args.supplemental_directory + '/manifest.json').parent
            verify_manifest(directory)
            receipt = load(directory / 'ci-regression.json')
            from build_current_report import historical_validation_root
            with historical_validation_root(receipt) as historical_root:
                validate_ci(historical_root, receipt, receipt['sourceIdentity'])
            validate_hosted(load(directory / 'verification.json'), receipt, sha(directory / 'ci-regression.json'))
            print('Snapshot belongs to a different source. Fresh evidence is required.')
            return 0
        if failed or not supplemental_valid:
            return 1
        return 0 if args.report_only or result['productionDecision'] == 'GO' else 2
    except (ValueError, KeyError, TypeError, OSError, subprocess.CalledProcessError) as error:
        print('Preflight failed:', error, file=sys.stderr)
        return 1


if __name__ == '__main__':
    raise SystemExit(main())
