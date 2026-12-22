"""Generate or verify the current-source closure index from a validated CI receipt."""
import argparse
from collections import Counter
import datetime as dt
import hashlib
import json
from pathlib import Path

from evaluate import ROOT, evaluate, load, registry_identity, sha, source_identity, verify_artifact
from ci_regression import validate

DIRECTORY = 'docs/current-source-closure'
INDEX = 'ops/readiness/current-evidence.json'
RECEIPT = DIRECTORY + '/ci-regression.json'
MANIFEST = DIRECTORY + '/manifest.json'
BASELINE = '3f2ddb5e7bd0c00c529aaa648ea1ce0ae868f267'


def write(path, obj):
    (ROOT / path).write_bytes((json.dumps(obj, indent=2, ensure_ascii=False) + '\n').encode())


def generate(run_url):
    receipt = load(ROOT / RECEIPT)
    if run_url != 'https://github.com/hruthik28/makerverse/actions/runs/' + receipt['runId']:
        raise ValueError('CI run URL mismatch')
    identity = source_identity()
    validate(ROOT, receipt, identity)
    registry = load(ROOT / 'ops/readiness/requirements.json')
    reference = dict(path=RECEIPT, sha256=sha(ROOT / RECEIPT))
    records = []
    for gate in registry['gates']:
        if gate['kind'] != 'local' or gate.get('implemented') is False or gate.get('offlineValidation'):
            continue
        validate(ROOT, receipt, identity, gate)
        records.append(dict(id='local-' + gate['id'], gate=gate['id'], status='PASS_LOCAL', scope='local',
                            provenance='current', verifiedAt=receipt['endUtc'], sourceIdentity=identity,
                            commit=receipt['sourceCommit'], ciRegression=RECEIPT, artifacts=[reference]))
    index = dict(schemaVersion=1, records=records)
    write(INDEX, index)
    now = dt.datetime.now(dt.timezone.utc)
    results = evaluate(ROOT, registry, index, identity, now)
    if any(r['status'] == 'FAILED' for r in results):
        raise ValueError('Generated evidence failed evaluation')
    by_id = {g['id']: g for g in registry['gates']}
    prior = evaluate(ROOT, registry, load(ROOT / 'ops/readiness/evidence.json'), identity, now)
    previous = {g['id']: g['status'] for g in prior}
    blockers = {b['id']: b for b in load(ROOT / 'ops/readiness/blockers.json')['blockers']}
    rows = []
    for result in results:
        gate = by_id[result['id']]
        kind = gate['kind']
        blocker = blockers.get(gate['id'], {})
        local_pass = result['status'] == 'PASS_LOCAL'
        rows.append(dict(id=gate['id'], criterion=gate.get('criterion', gate['requirement']),
                         previousDisposition=previous[gate['id']], implementation=gate.get('implementation',
                         'Separately gated' if gate.get('implemented') is False else 'See governing requirement'),
                         evidence=result['artifacts'], validation=result['checks'],
                         requiredEnvironment=({'local': 'Disposable CI or local verification',
                         'target': 'Authorized target environment', 'owner': 'Accountable owner decision',
                         'authorization': 'Explicit scoped authorization', 'provenance': 'Original historical custody',
                         'applicability': 'Recorded scope decision',
                         'resource-policy': 'Authorized target and numerical owner decision'})[kind],
                         requiredAuthorization=blocker.get('authority', 'Existing non-production engineering scope'
                             if kind == 'local' else 'Recorded applicability decision'),
                         missingEvidence=None if local_pass or result['status'] == 'NOT_APPLICABLE' else
                             blocker.get('evidence', result['closure']),
                         automatedClosurePath=('Source-bound CI receipt' if local_pass else
                             'Full focused inventory including historical references' if gate.get('offlineValidation')
                             else blocker.get('command', 'No additional automated closure established')),
                         dependencies=result['dependencies'], finalDisposition=result['status']))
    counts = dict(Counter(r['status'] for r in results))
    report = dict(schemaVersion=1, evaluatedAt=now.isoformat(), baselineCommit=BASELINE,
                  testedCommit=receipt['sourceCommit'], sourceIdentity=identity, ciRun=run_url,
                  registrySha256=registry_identity(registry), productionDecision='NO_GO',
                  counts=counts, gates=rows)
    write(DIRECTORY + '/readiness.json', report)
    files = [INDEX, RECEIPT, DIRECTORY + '/readiness.json', DIRECTORY + '/provenance.json',
             DIRECTORY + '/focused.json', 'docs/PRODUCTION_READINESS_ASSESSMENT.md',
             'docs/RELEASE_BLOCKERS.md', 'docs/PROJECT_STATUS.md']
    write(MANIFEST, dict(schemaVersion=1, scope='current-source-disposable',
                         sourceIdentity=identity, testedCommit=receipt['sourceCommit'], ciRun=run_url,
                         artifacts=[dict(path=p, sha256=sha(ROOT / p)) for p in files]))


def verify():
    manifest = load(ROOT / MANIFEST)
    expected = {INDEX, RECEIPT, DIRECTORY + '/readiness.json', DIRECTORY + '/provenance.json',
                DIRECTORY + '/focused.json', 'docs/PRODUCTION_READINESS_ASSESSMENT.md',
                'docs/RELEASE_BLOCKERS.md', 'docs/PROJECT_STATUS.md'}
    entries = manifest['artifacts']
    if (manifest['schemaVersion'] != 1 or manifest['scope'] != 'current-source-disposable' or
            len(entries) != len(expected) or {a['path'] for a in entries} != expected):
        raise ValueError('Current manifest inventory mismatch')
    for entry in entries:
        verify_artifact(ROOT, entry)
    identity = source_identity()
    receipt = load(ROOT / RECEIPT)
    validate(ROOT, receipt, identity)
    if (manifest['sourceIdentity'] != identity or manifest['testedCommit'] != receipt['sourceCommit'] or
            manifest['ciRun'] != 'https://github.com/hruthik28/makerverse/actions/runs/' + receipt['runId']):
        raise ValueError('Current manifest source or run mismatch')
    registry = load(ROOT / 'ops/readiness/requirements.json')
    results = evaluate(ROOT, registry, load(ROOT / INDEX), identity, dt.datetime.now(dt.timezone.utc))
    report = load(ROOT / (DIRECTORY + '/readiness.json'))
    if (report['productionDecision'] != 'NO_GO' or report['sourceIdentity'] != identity or
            report['registrySha256'] != registry_identity(registry) or
            {g['id']: g['finalDisposition'] for g in report['gates']} != {g['id']: g['status'] for g in results} or
            report['counts'] != dict(Counter(g['status'] for g in results)) or
            any(g['status'] == 'FAILED' for g in results)):
        raise ValueError('Current evaluation mismatch')
    return True


if __name__ == '__main__':
    p = argparse.ArgumentParser()
    p.add_argument('--generate', metavar='CI_RUN_URL')
    args = p.parse_args()
    if args.generate:
        generate(args.generate)
    else:
        verify()
        print('Current closure manifest and evaluator verified')
