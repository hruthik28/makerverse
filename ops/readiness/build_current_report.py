"""Generate or verify the current-source closure index from a validated CI receipt."""
import argparse
from collections import Counter
import datetime as dt
import hashlib
import importlib.util
import json
from pathlib import Path
import subprocess
import tempfile
from contextlib import contextmanager

from evaluate import ROOT, evaluate, load, registry_identity, sha, source_identity, timestamp, verify_artifact
from ci_regression import TOOLS, committed_identities, validate

DIRECTORY = 'docs/current-source-closure'
INDEX = 'ops/readiness/current-evidence.json'
RECEIPT = DIRECTORY + '/ci-regression.json'
MANIFEST = DIRECTORY + '/manifest.json'
VERIFICATION = DIRECTORY + '/verification.json'
BASELINE = '3f2ddb5e7bd0c00c529aaa648ea1ce0ae868f267'


def write(path, obj):
    (ROOT / path).write_bytes((json.dumps(obj, indent=2, ensure_ascii=False) + '\n').encode())


def verify_hosted(receipt):
    hosted = load(ROOT / VERIFICATION)
    if (hosted.get('sourceCommit') != receipt['sourceCommit'] or
            hosted.get('runId') != receipt['runId'] or hosted.get('conclusion') != 'success' or
            {j['name'] for j in hosted['jobs']} !=
            {'frontend', 'backend', 'packaged', 'dependencies', 'scoped-verification'} or
            len(hosted['jobs']) != 5 or any(j['conclusion'] != 'success' for j in hosted['jobs'])):
        raise ValueError('Complete hosted CI results required')
    if (set(hosted.get('security', {})) != {'image-security-evidence', 'dependency-security-evidence'} or
            any(s.get('status') != 'PASSED' or s.get('findings') != 0 for s in hosted['security'].values()) or
            not any(s['name'] == 'Review pull request dependencies' and s['conclusion'] == 'success'
                    for j in hosted['jobs'] if j['name'] == 'dependencies' for s in j['steps'])):
        raise ValueError('Successful dependency and image security evidence required')
    return hosted


def generate(run_url):
    receipt = load(ROOT / RECEIPT)
    if run_url != 'https://github.com/hruthik28/makerverse/actions/runs/' + receipt['runId']:
        raise ValueError('CI run URL mismatch')
    identity = source_identity()
    validate(ROOT, receipt, identity)
    verify_hosted(receipt)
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
    old_index = load(ROOT / 'ops/readiness/evidence.json')
    prior = evaluate(ROOT, registry, old_index, identity, now)
    historical = {r['gate']: r for r in old_index['records']}
    previous = {g['id']: g['status'] for g in prior}
    blockers = {b['id']: b for b in load(ROOT / 'ops/readiness/blockers.json')['blockers']}
    rows = []
    for result in results:
        gate = by_id[result['id']]
        kind = gate['kind']
        blocker = blockers.get(gate['id'], {})
        old = historical.get(gate['id'])
        local_pass = result['status'] == 'PASS_LOCAL'
        rows.append(dict(id=gate['id'], criterion=gate.get('criterion', gate['requirement']),
                         previousDisposition=previous[gate['id']], implementation=gate.get('implementation',
                         'Separately gated' if gate.get('implemented') is False else 'See governing requirement'),
                         historicalEvidence=(dict(sourceIdentity=old['sourceIdentity'],
                             commit=old.get('commit', 'NOT_RECORDED'),
                             artifacts=old['artifacts'],
                             disposition='STALE_FOR_CURRENT_SOURCE' if old['sourceIdentity'] != identity
                             else 'SOURCE_MATCH') if old else None),
                         requiredTests=gate.get('tests', []), requiredBrowserTests=gate.get('browserTests', []),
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
             DIRECTORY + '/focused.json', VERIFICATION, 'docs/PRODUCTION_READINESS_ASSESSMENT.md',
             'docs/RELEASE_BLOCKERS.md', 'docs/PROJECT_STATUS.md', 'docs/CURRENT_SOURCE_CLOSURE.md']
    write(MANIFEST, dict(schemaVersion=1, scope='current-source-disposable',
                         sourceIdentity=identity, testedCommit=receipt['sourceCommit'], ciRun=run_url,
                         artifacts=[dict(path=p, sha256=sha(ROOT / p)) for p in files]))


@contextmanager
def historical_validation_root(receipt):
    # Validate sealed evidence with the exact tool bytes recorded at its commit.
    # The temporary directory is inside the repository so Git can resolve the
    # pinned objects. Current evaluation never uses this historical overlay.
    commit = receipt['sourceCommit']
    with tempfile.TemporaryDirectory(prefix='.historical-verification-', dir=ROOT) as directory:
        root = Path(directory)
        for name in TOOLS:
            data = subprocess.check_output(['git', 'show', commit + ':' + name], cwd=ROOT)
            if name == 'ops/readiness/ci_regression.py':
                if (ROOT / name).read_bytes().replace(b'\r\n', b'\n') != data.replace(b'\r\n', b'\n'):
                    raise ValueError('Historical evaluator implementation differs')
            destination = root / name
            destination.parent.mkdir(parents=True, exist_ok=True)
            destination.write_bytes(data)
        index = load(ROOT / INDEX)
        paths = {a['path'] for r in index['records'] for a in r.get('artifacts', [])}
        paths.update(g['decision']['path'] for g in load(ROOT / 'ops/readiness/requirements.json')['gates']
                     if 'decision' in g)
        for name in paths:
            source = (ROOT / name).resolve()
            if not source.is_relative_to(ROOT) or not source.is_file():
                raise ValueError('Invalid historical artifact')
            destination = root / name
            destination.parent.mkdir(parents=True, exist_ok=True)
            destination.write_bytes(source.read_bytes())
        yield root


def historical_evaluator(root):
    # The sealed receipt must be evaluated by its own Git-pinned implementation.
    # Loading that copy keeps later security fixes out of historical results.
    path = root / 'ops/readiness/evaluate.py'
    spec = importlib.util.spec_from_file_location('sealed_historical_evaluator', path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def verify(historical=False):
    manifest = load(ROOT / MANIFEST)
    expected = {INDEX, RECEIPT, DIRECTORY + '/readiness.json', DIRECTORY + '/provenance.json',
                DIRECTORY + '/focused.json', VERIFICATION, 'docs/PRODUCTION_READINESS_ASSESSMENT.md',
                'docs/RELEASE_BLOCKERS.md', 'docs/PROJECT_STATUS.md', 'docs/CURRENT_SOURCE_CLOSURE.md'}
    entries = manifest['artifacts']
    if (manifest['schemaVersion'] != 1 or manifest['scope'] != 'current-source-disposable' or
            len(entries) != len(expected) or {a['path'] for a in entries} != expected):
        raise ValueError('Current manifest inventory mismatch')
    for entry in entries:
        if entry['path'] == 'docs/PROJECT_STATUS.md' and sha(ROOT / entry['path']) != entry['sha256']:
            # The prior campaign sealed this status document at its integration
            # commit. Preserve and verify those exact Git bytes after updates.
            previous = subprocess.check_output(
                ['git', 'show', '5f173fea349191b7ccc5d7578d93fc3bb5756d1e:' + entry['path']], cwd=ROOT)
            if hashlib.sha256(previous).hexdigest() != entry['sha256']:
                raise ValueError('Historical status document hash mismatch')
        else:
            verify_artifact(ROOT, entry)
    receipt = load(ROOT / RECEIPT)
    # Historical verification authenticates the sealed receipt against its exact
    # Git objects. The default mode still requires the working source identity.
    identity = (committed_identities(ROOT, receipt['sourceCommit'])[0]
                if historical else source_identity())
    if not historical:
        validate(ROOT, receipt, identity)
    verify_hosted(receipt)
    if (manifest['sourceIdentity'] != identity or manifest['testedCommit'] != receipt['sourceCommit'] or
            manifest['ciRun'] != 'https://github.com/hruthik28/makerverse/actions/runs/' + receipt['runId']):
        raise ValueError('Current manifest source or run mismatch')
    registry = load(ROOT / 'ops/readiness/requirements.json')
    report = load(ROOT / (DIRECTORY + '/readiness.json'))
    as_of = timestamp(report['evaluatedAt'])
    if as_of > dt.datetime.now(dt.timezone.utc) or as_of < timestamp(receipt['endUtc']):
        raise ValueError('Invalid recorded evaluation time')
    if historical:
        # The sealed report binds the registry at the tested commit, not a
        # later registry with additional gate dependencies.
        registry = json.loads(subprocess.check_output(
            ['git', 'show', receipt['sourceCommit'] + ':ops/readiness/requirements.json'], cwd=ROOT))
        with historical_validation_root(receipt) as historical_root:
            validate(historical_root, receipt, identity)
            results = historical_evaluator(historical_root).evaluate(
                historical_root, registry, load(ROOT / INDEX), identity, as_of)
    else:
        results = evaluate(ROOT, registry, load(ROOT / INDEX), identity, as_of)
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
    p.add_argument('--historical', action='store_true', help='Verify the sealed source at its recorded Git commit')
    args = p.parse_args()
    if args.generate and args.historical:
        p.error('--generate and --historical are mutually exclusive')
    if args.generate:
        generate(args.generate)
    else:
        verify(historical=args.historical)
        print('Sealed closure manifest and evaluator verified' if args.historical else
              'Current closure manifest and evaluator verified')
