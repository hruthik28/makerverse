"""Verify the external closure package and reproduce its historical gate evaluation."""
import argparse
import collections
import json
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/readiness'))
from evaluate import evaluate, load, safe, sha, source_identity, timestamp, verify_artifact
from automation_identity import automation_identity

BASE = ROOT / 'docs/evidence/operational-readiness-2eefd6cb714b45f285acf1f58f93610c'
BASE_PIN = 'ae9ca87a8b8495400c93f8ff8206b9684a5bf873979dc1969161ef7ab9e1312a'


def verify(path, pin=None):
    manifest = load(path)
    if pin and sha(path) != pin:
        raise ValueError('Manifest pin mismatch')
    if manifest['schemaVersion'] != 1 or manifest['scope'] != 'external-closure-local-review':
        raise ValueError('Unsupported external closure manifest')
    package = path.resolve().parent
    seen = set()
    for item in manifest['artifacts']:
        target = verify_artifact(ROOT, item)
        if not target.is_relative_to(package) or target in seen:
            raise ValueError('Duplicate or external package artifact')
        seen.add(target)
    if seen != {p.resolve() for p in package.rglob('*') if p.is_file() and p.resolve() != path.resolve()}:
        raise ValueError('Package inventory mismatch')
    for item in manifest['closureTools']:
        verify_artifact(ROOT, item)
    if sha(BASE / 'manifest.json') != BASE_PIN:
        raise ValueError('Baseline manifest changed')
    execution = load(package / 'execution.json')
    if (execution['result'] != 'PASS_LOCAL_CLOSURE_CHECKS' or execution['targetOperations'] != 0 or
            execution['ownerDecisionsAccepted'] != 0 or execution['cleanup'] != 'NO_TARGET_RESOURCES_CREATED' or
            execution['sourceIdentity'] != source_identity() or
            execution['sourceIdentityAfter'] != execution['sourceIdentity'] or
            execution['automationIdentity'] != automation_identity() or
            execution['automationIdentityAfter'] != execution['automationIdentity']):
        raise ValueError('Execution scope or identity mismatch')
    checks = execution['commands']
    expected = ['baseline', 'discovery', 'visual', 'paper-history', 'migration-catalog', 'target-tests',
                'engine-tests', 'preflight', 'inventory', 'requests']
    if ([r['stage'] for r in checks] != expected or
            any(r['exitCode'] != (2 if r['stage'] == 'preflight' else 0) or
                r['expectedExitCode'] != r['exitCode'] for r in checks)):
        raise ValueError('Incomplete or failed closure checks')
    recorded = load(package / 'evaluation/evaluation.json')
    results = evaluate(ROOT, load(BASE / 'requirements.json'), load(BASE / 'local-evidence.json'),
                       execution['sourceIdentity'], timestamp(recorded['evaluatedAt']),
                       local_run=(BASE / 'regression-run.json').relative_to(ROOT).as_posix())
    if results != recorded['gates'] or recorded['release'] != 'BLOCKED':
        raise ValueError('Evaluation cannot be reproduced')
    baseline = load(BASE / 'evaluation/evaluation.json')
    old = {g['id']: g['status'] for g in baseline['gates']}
    transitions = [dict(gate=g['id'], before=old[g['id']], after=g['status'])
                   for g in results if old[g['id']] != g['status']]
    if load(package / 'gate-transitions.json')['transitions'] != transitions:
        raise ValueError('Gate transitions differ')
    expected_gates = [dict(gate=g['id'], before=old[g['id']], after=g['status'],
                           dependencies=g['dependencies'], evidence='evaluation/evaluation.json') for g in results]
    if load(package / 'gate-transitions.json')['gates'] != expected_gates:
        raise ValueError('Gate comparison inventory differs')
    requests = load(package / 'decision-requests.json')['requests']
    refs = {}
    for item in load(package / 'current-references.json')['references']:
        key = (item['original'], item['sha256'])
        copy = safe(ROOT, item['path'])
        if key in refs or not copy.is_relative_to(package) or sha(copy) != key[1]:
            raise ValueError('Invalid current reference snapshot')
        refs[key] = copy
    for request in requests:
        if request['decision'] is not None or request['authorityReference'] is not None:
            raise ValueError('Unexpected approval')
        for item in request['supportingArtifacts']:
            if (item['path'], item['sha256']) not in refs:
                verify_artifact(ROOT, item)
    if len(requests) != 18 or len({r['gate'] for r in requests}) != 18:
        raise ValueError('Request inventory mismatch')
    review = load(package / 'authorization-review.json')
    if (review['targetExecutionAuthorized'] is not False or review['ownerDecisionsReceived'] != 0 or
            {r['gate'] for r in review['reviewedRequests']} != {r['gate'] for r in requests} or
            any(r['newDecision'] is not None or r['authorizationEstablished'] is not False
                for r in review['reviewedRequests'])):
        raise ValueError('Authorization review mismatch')
    repeat = load(package / 'visual-repeat.json')
    baseline_visual = load(BASE / 'visual/report.json')
    from collect_visual import validate_metadata
    expected_visual = {r['file']: (group, r) for group in ('captures', 'stateCaptures')
                       for r in baseline_visual[group]}
    if repeat['sourceIdentity'] != execution['sourceIdentity'] or repeat['exitCode'] != 0:
        raise ValueError('Visual repeat identity mismatch')
    seen_visual = set()
    for row in repeat['comparisons']:
        name = row['file']
        if name in seen_visual or name not in expected_visual:
            raise ValueError('Visual comparison inventory mismatch')
        seen_visual.add(name)
        group, baseline_capture = expected_visual[name]
        image = package / 'visual-repeat' / name
        metadata = image.with_suffix('.json')
        if (row['group'] != group or row['baselineSha256'] != baseline_capture['sha256'] or
                row['repeatSha256'] != sha(image) or row['metadataSha256'] != sha(metadata) or
                row['identical'] != (row['baselineSha256'] == row['repeatSha256'])):
            raise ValueError('Visual comparison hash mismatch')
        width, height = map(int, baseline_capture['viewport'].split('x'))
        validate_metadata(load(metadata), image.stem, width, height, image,
                          timestamp(repeat['logCreatedUtc']).timestamp(),
                          timestamp(repeat['logLastWriteUtc']).timestamp())
    if seen_visual != set(expected_visual):
        raise ValueError('Incomplete visual comparison')
    git_search = load(package / 'git-object-search.json')
    if git_search['matches'] or git_search['reachableCommits'] != 0:
        raise ValueError('Historical provenance requires renewed review')
    if load(package / 'supplemental-execution.json')['cleanup'] != 'PASS_LOCAL':
        raise ValueError('Disposable cleanup unverified')
    return dict(status='PASS_LOCAL_CLOSURE_CHECKS', release='BLOCKED', artifacts=len(seen),
                transitions=len(transitions), unapprovedRequests=len(requests), manifestSha256=sha(path),
                gateStatuses=dict(collections.Counter(g['status'] for g in results)))


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--manifest', required=True, type=Path)
    parser.add_argument('--sha256')
    args = parser.parse_args()
    try:
        print(json.dumps(verify(args.manifest.resolve(), args.sha256), indent=2))
    except (ValueError, KeyError, TypeError, OSError) as error:
        print('Verification failed:', error, file=sys.stderr)
        raise SystemExit(1)
