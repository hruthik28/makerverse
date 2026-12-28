"""Build and verify a local campaign manifest. Historical packages remain untouched."""
import argparse
import datetime as dt
import importlib.util
import json
from pathlib import Path
import re
import sys

from evaluate import ROOT, evaluate, load, registry_identity, safe, sha, source_identity, timestamp, verify_artifact


def build(directory, record_path):
    record = load(record_path)
    files = sorted(p for p in directory.rglob('*') if p.is_file() and p != directory / 'manifest.json')
    artifacts = [dict(path=p.relative_to(ROOT).as_posix(), sha256=sha(p)) for p in files]
    manifest = dict(schemaVersion=2 if record.get('schemaVersion') == 3 else 1,
                    scope='local-disposable', runId=record['runId'],
                    sourceIdentity=record['sourceIdentity'], createdAt=dt.datetime.now(dt.timezone.utc).isoformat(),
                    runRecord=record_path.relative_to(ROOT).as_posix(), artifacts=artifacts)
    (directory / 'manifest.json').write_text(json.dumps(manifest, indent=2) + '\n', encoding='utf-8')


def validate_schema(manifest_version, run_version, has_environment):
    if (manifest_version == 2 and run_version == 3 and has_environment or
            manifest_version == 1 and run_version == 1 and not has_environment):
        return
    raise ValueError('Manifest and campaign schema mismatch')


def verify(path, root=ROOT, require_current=True):
    manifest = load(path)
    if manifest.get('schemaVersion') not in (1, 2) or manifest.get('scope') != 'local-disposable':
        raise ValueError('Unsupported manifest scope or schema')
    now = dt.datetime.now(dt.timezone.utc)
    created = timestamp(manifest['createdAt'])
    if created > now or not re.fullmatch(r'source-set-sha256:[0-9a-f]{64}', manifest['sourceIdentity']):
        raise ValueError('Invalid manifest time or source identity')
    if require_current and manifest['sourceIdentity'] != source_identity(root):
        raise ValueError('Source identity differs from current source')
    seen = set()
    for artifact in manifest['artifacts']:
        resolved = verify_artifact(root, artifact)
        if resolved in seen:
            raise ValueError('Duplicate artifact: ' + artifact['path'])
        seen.add(resolved)
    directory = path.resolve().parent
    inventory = {p.resolve() for p in directory.rglob('*') if p.is_file() and p.resolve() != path.resolve()}
    if seen != inventory:
        raise ValueError('Manifest inventory differs from package files')
    record_path = safe(root, manifest['runRecord'])
    if record_path not in seen:
        raise ValueError('Run record not covered by manifest')
    run = load(record_path)
    validate_schema(manifest['schemaVersion'], run.get('schemaVersion'), (directory / 'environment.json').exists())
    if run['runId'] != manifest['runId'] or run['sourceIdentity'] != manifest['sourceIdentity']:
        raise ValueError('Run identity conflict')
    start, end = timestamp(run['startUtc']), timestamp(run['endUtc'])
    if not start <= end <= created:
        raise ValueError('Invalid run timestamps')
    names = set()
    for check in run['checks']:
        expected = check.get('expectedExitCodes', [0] * len(check['commandExitCodes']))
        if (check['name'] in names or type(check['exitCode']) is not int or
                len(check['commands']) != len(check['commandExitCodes']) or
                check['commandExitCodes'] != expected or
                any(type(c) is not int for c in check['commandExitCodes']) or
                any(c != 0 for c in expected) and
                not (check['name'] == 'preflight' and expected == [0, 2, 0, 0, 0])):
            raise ValueError('Duplicate check or invalid exit code')
        names.add(check['name'])
        log = safe(root, check['log'])
        if log not in seen or sha(log) != check['logSha256']:
            raise ValueError('Check log missing or changed')
        if not start <= timestamp(check['startUtc']) <= timestamp(check['endUtc']) <= end:
            raise ValueError('Check timestamps outside run')
    required = {'regression', 'resources', 'visual', 'operations', 'validators', 'preflight', 'cleanup'}
    if names != required:
        raise ValueError('Incomplete check inventory')
    if any(c['exitCode'] != 0 for c in run['checks']) or run['cleanup'] != 'PASS_LOCAL':
        raise ValueError('Incomplete or failed campaign checks')
    if run.get('sourceIdentityAfterRun') != run['sourceIdentity']:
        raise ValueError('Source changed during campaign')
    if run.get('disposition') != 'BLOCKED':
        raise ValueError('Local campaign cannot establish release authorization')
    if run.get('schemaVersion') == 3:
        environment = load(directory / 'environment.json')
        if (run.get('environmentRecordSha256') != sha(directory / 'environment.json') or
                environment.get('scope') != 'local-disposable' or not environment.get('versions') or
                not environment.get('hostPlatform')):
            raise ValueError('Environment record mismatch')
        from blocker_inventory import inventory, with_evaluation
        inventory_report = with_evaluation(inventory(root), load(directory / 'evaluation/evaluation.json'), root)
        if load(directory / 'blocker-inventory.json') != inventory_report:
            raise ValueError('Blocker inventory mismatch')
        from audit_paper_history import audit
        if load(directory / 'paper-history.json') != audit(root):
            raise ValueError('Paper provenance audit mismatch')
    if run.get('schemaVersion') == 3:
        from automation_identity import automation_identity
        tooling = automation_identity(root)
        if run.get('automationIdentity') != tooling or run.get('automationIdentityAfterRun') != tooling:
            raise ValueError('Automation identity mismatch')
    # Revalidate the supporting records as well as their outer hashes.
    regression = load(directory / 'regression-run.json')
    log = directory / 'regression.log'
    if (regression.get('exitCode') != 0 or regression.get('logSha256', '').lower() != sha(log)
            or regression.get('sourceIdentityBeforeRun') != manifest['sourceIdentity']
            or regression.get('sourceIdentityAfterRun') != manifest['sourceIdentity']):
        raise ValueError('Regression record does not match campaign')
    evidence_path = (directory / 'local-evidence.json').relative_to(root).as_posix()
    run_path = (directory / 'regression-run.json').relative_to(root).as_posix()
    recorded = load(directory / 'evaluation/evaluation.json')
    evaluated = timestamp(recorded['evaluatedAt'])
    if not start <= evaluated <= created:
        raise ValueError('Evaluation timestamp outside campaign')
    registry_path = directory / 'requirements.json'
    if (recorded.get('registryFileSha256') != sha(registry_path) or
            recorded.get('registrySha256') != registry_identity(load(registry_path))):
        raise ValueError('Registry identity mismatch')
    results = evaluate(root, load(registry_path), load(safe(root, evidence_path)),
                       manifest['sourceIdentity'], evaluated, local_run=run_path)
    if (recorded['sourceIdentity'] != manifest['sourceIdentity'] or recorded['release'] != 'BLOCKED'
            or recorded['gates'] != results or any(g['status'] == 'FAILED' for g in results)):
        raise ValueError('Acceptance disposition cannot be reproduced')
    visual = load(directory / 'visual/report.json')
    if visual['sourceIdentity'] != manifest['sourceIdentity'] or visual['regressionLogSha256'] != sha(log):
        raise ValueError('Visual source or regression mismatch')
    from collect_visual import verify_report
    if (visual.get('schemaVersion') != 2 or visual.get('scope') != 'local-disposable' or
            visual.get('subjectiveReview') != 'BLOCKED_OWNER_DECISION'):
        raise ValueError('Unsupported visual report or approval')
    verify_report(visual, directory / 'visual', regression)
    from operations import operational_log
    probe = operational_log(root, directory / 'regression-run.json', log, require_failure_probes=True)
    if load(directory / 'operations-report.json') != probe:
        raise ValueError('Operational report mismatch')
    resource = load(directory / 'resource-run.json')
    if (resource['exitCode'] != 0 or resource.get('cleanupVerified') is not True or
            resource['logSha256'].lower() != sha(directory / 'resource-raw.log')):
        raise ValueError('Resource run mismatch')
    raw = (directory / 'resource-raw.log').read_text(encoding='utf-8-sig')
    measurements = [json.loads(line.strip()) for line in raw.splitlines() if line.strip().startswith('{"schemaVersion":2,')]
    spec = importlib.util.spec_from_file_location('resource_summary', root / 'ops/closure-resource/summarize-local.py')
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    summary = load(directory / 'resource-summary.json')
    if (summary['measurements'] != measurements or summary['formats'] != module.summarize(measurements)
            or summary['targetApproval'] is not False or 'Local resource workspace removed' not in raw):
        raise ValueError('Resource summary mismatch')
    requests = load(directory / 'decision-requests.json')
    items = requests['workItems'] if requests.get('schemaVersion') == 2 else requests['requests']
    if (requests['evaluationSha256'] != sha(directory / 'evaluation/evaluation.json') or
            any(r.get('decision') is not None for r in items) or
            (requests.get('schemaVersion') == 2 and any(
                'proposedDecisionWording' in r or r.get('classification') not in
                ('AI_EXECUTION', 'TECHNICAL_EVIDENCE', 'OWNER_RELEASE_GRANT') for r in items))):
        raise ValueError('Decision request integrity mismatch')
    gates = {g['id']: g for g in recorded['gates']}
    requested = set()
    for request in items:
        gid = request['gate']
        if gid in requested or gid not in gates or request['currentStatus'] != gates[gid]['status']:
            raise ValueError('Decision request gate mismatch')
        requested.add(gid)
        for artifact in request['supportingArtifacts']:
            verify_artifact(root, artifact)
    return dict(status='PASS_LOCAL', runId=run['runId'], artifacts=len(seen),
                checks=len(names), sourceIdentity=run['sourceIdentity'],
                release='BLOCKED', manifestSha256=sha(path))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--manifest', type=Path, required=True)
    parser.add_argument('--build-run', type=Path)
    parser.add_argument('--report', type=Path)
    args = parser.parse_args()
    try:
        if args.build_run:
            if args.manifest.exists():
                raise ValueError('Manifest already exists')
            build(args.manifest.parent.resolve(), args.build_run.resolve())
        result = verify(args.manifest)
        code = 0
    except (ValueError, KeyError, TypeError, OSError) as error:
        result, code = dict(status='FAILED', reason=str(error)), 1
    text = json.dumps(result, indent=2) + '\n'
    if args.report:
        args.report.write_text(text, encoding='utf-8')
    print(text, end='')
    return code


if __name__ == '__main__':
    raise SystemExit(main())
