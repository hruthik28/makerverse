"""Create a scoped reconciliation without changing the acceptance evaluator."""
import argparse
import collections
import datetime as dt
import hashlib
import json
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
QA = ROOT / 'docs/evidence/qa-accessibility-20261219T132622Z'
PIN = '6dd72651decf49a366c6bd2d7db02d4a0a1348f42b518be3699ee62ee1ac2d06'
SOURCE = 'source-set-sha256:31c08feff52bc4a681453d22641c652bb588970b5f26517e39ee3562cbc055c2'
BASE = ROOT / 'docs/evidence/operational-readiness-2eefd6cb714b45f285acf1f58f93610c'
PRIOR = ROOT / 'docs/evidence/external-closure-0e1da9ecdcda453ca6b740c22caaee02'
sys.path.insert(0, str(ROOT / 'ops/readiness'))
from evaluate import source_identity


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def read(path):
    return json.loads(path.read_text(encoding='utf-8-sig'))


def write(path, value):
    path.write_text(json.dumps(value, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')


def ref(path):
    return dict(path=path.relative_to(ROOT).as_posix(), sha256=sha(path))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    out = args.output.resolve()
    if not out.is_relative_to(ROOT / 'docs/evidence') or out.exists():
        parser.error('Use a new directory under docs/evidence')
    subprocess.run([sys.executable, '-B', str(ROOT / 'ops/verification/verify-qa-accessibility.py'),
                    str(QA), '--expected-sha256', PIN], check=True, cwd=ROOT)
    if source_identity() != SOURCE or read(QA / 'source-inventory.json')['identity'] != SOURCE:
        raise ValueError('QA source identity differs from current source')
    inventory = read(QA / 'source-inventory.json')['files']
    for item in inventory:
        if sha(ROOT / item['path']).upper() != item['sha256'].upper():
            raise ValueError('Source inventory mismatch: ' + item['path'])
    changed = []
    for item in read(QA / 'changed-files.json')['files']:
        current = ROOT / item['path']
        snapshot = QA / 'documents' / item['path']
        matched = current if current.is_file() and sha(current) == item['sha256'] else snapshot
        if not matched.is_file() or sha(matched) != item['sha256']:
            raise ValueError('Changed-file provenance mismatch: ' + item['path'])
        changed.append(dict(path=item['path'], verifiedAgainst=ref(matched)))
    out.mkdir(parents=True)
    write(out / 'qa-integrity.json', dict(manifest=ref(QA / 'manifest.json'), sourceIdentity=SOURCE,
          sourceFilesVerified=len(inventory), changedFiles=changed,
          provenance='Pinned local QA package. Hashes establish integrity, not owner or target authority.'))
    result = subprocess.run([sys.executable, '-B', str(ROOT / 'ops/readiness/evaluate.py'),
                             '--output', str(out / 'preflight')], cwd=ROOT, capture_output=True, text=True)
    (out / 'preflight-command.log').write_text(
        'python -B ops/readiness/evaluate.py --output <new-package>/preflight\n'
        + result.stdout + result.stderr + f'\nexit={result.returncode}\n', encoding='utf-8')
    if result.returncode != 1 or not (out / 'preflight/evaluation.json').is_file():
        raise ValueError('Unexpected preflight result, review before sealing')
    current = read(out / 'preflight/evaluation.json')
    previous = read(PRIOR / 'evaluation/evaluation.json')
    registry = read(ROOT / 'ops/readiness/requirements.json')
    old = {g['id']: g for g in previous['gates']}
    definitions = {g['id']: g for g in registry['gates']}
    if len(old) != 43 or set(old) != set(definitions) or len(current['gates']) != 43:
        raise ValueError('Gate inventory mismatch')
    rows = []
    for gate in current['gates']:
        gid = gate['id']
        definition = definitions[gid]
        prior = old[gid]['status']
        status = gate['status']
        mismatch = status == 'FAILED' and 'Source identity mismatch' in gate['checks']
        if status == 'FAILED' and not mismatch:
            raise ValueError('Unexpected evaluator failure: ' + gid)
        reason = ('Pinned regression belongs to an older source identity. The QA campaign provides '
                  'supplementary evidence but lacks an accepted complete, source-stable regression record.'
                  if mismatch else definition.get('closure') or definition.get('criterion', ''))
        supplement = None
        if gate['kind'] == 'local' and prior == 'PASS_LOCAL':
            if gid.startswith('paper-'):
                scope = 'Private digital and disposable Paper verification only'
            elif gid.startswith(('book-', 'brick-')):
                scope = 'Local studio calculations and applicable saved workflows'
            elif gid == 'responsive-and-accessible-workflows':
                scope = 'Scoped accessibility, native zoom and real browser workflows'
            elif gid == 'limits-and-load':
                scope = 'Local boundary regression only; no new target capacity evidence'
            else:
                scope = 'Local regression and scoped QA checks only'
            supplement = dict(manifest=ref(QA / 'manifest.json'),
                              runRecord=ref(QA / 'run-record.json'),
                              regressionLog=ref(QA / 'logs/full-e2e.log'),
                              scope=scope, authority='Supplementary only')
        rows.append(dict(id=gid, requirement=definition['requirement'], kind=gate['kind'],
                         historicalStatus=prior, currentEvaluatorStatus=status, reason=reason,
                         qaSupplement=supplement,
                         dependencies=gate['dependencies']))
    write(out / 'gate-reconciliation.json', dict(sourceIdentity=SOURCE, historicalEvaluation=ref(
          PRIOR / 'evaluation/evaluation.json'), currentEvaluation=ref(out / 'preflight/evaluation.json'),
          formalTransitions=[], evaluatorStatusDifferences=[r['id'] for r in rows
              if r['historicalStatus'] != r['currentEvaluatorStatus']], gates=rows))
    requests = read(BASE / 'decision-requests.json')['requests']
    if len(requests) != 18 or any(r['decision'] is not None for r in requests):
        raise ValueError('Expected 18 unapproved historical requests')
    handoff = []
    for r in requests:
        kind = r['kind']
        format_text = {
            'target': 'Signed scoped target attestation and gate-specific submission with hashed redacted observations, environment, authorization, timestamps, expiry and cleanup.',
            'owner': 'Signed scoped owner decision with authority identity, source and registry identities, evidence hashes and decision time.',
            'authorization': 'Separate signed scoped authorization identifying the exact action, prerequisites, authority and evidence hashes.',
            'provenance': 'Authentic original bytes with custody history and the exact recorded SHA-256, or an explicit owner disposition of the limitation.',
            'resource-policy': 'Authenticated target measurements and separately approved limits with a validated same-environment comparison.'
        }[kind]
        handoff.append(dict(gate=r['gate'], requirement=r['requiredEvidence'], responsible=r['responsibleAuthority'],
            requiredFormatAndProvenance=format_text, historicalSupportingArtifacts=r['supportingArtifacts'],
            handoff=r['handoff'], localPreparation=r['collectionAction'],
            localPreparationStatus='Existing local preparation documented; external prerequisites remain open',
            blocker=old[r['gate']]['status'], reason=r['reason'], verificationCommand=r['verificationCommand'],
            decision=None, authorityReference=None))
    write(out / 'external-handoff.json', dict(schemaVersion=1, sourceIdentity=SOURCE,
          historicalRequests=ref(BASE / 'decision-requests.json'), requests=handoff))
    write(out / 'summary.json', dict(sourceIdentity=SOURCE, qaManifestSha256=PIN,
          createdAt=dt.datetime.now(dt.timezone.utc).isoformat(), evaluatorExit=result.returncode,
          release=current['release'], gateCounts=dict(collections.Counter(g['status'] for g in current['gates'])),
          historicalCounts=dict(collections.Counter(g['status'] for g in previous['gates'])),
          formalTransitions=0, externalRequests=18, targetOperations=0, ownerDecisionsAccepted=0,
          clock='Production authority not provisioned or contacted; migration initializes FENCED.',
          paper='Runtime remains inactive by default and disposable profile restriction.',
          limits='Static configuration review cannot establish actual target state.'))
    print('Reconciled 43 gates and 18 requests. Preflight', current['release'])


if __name__ == '__main__':
    main()
