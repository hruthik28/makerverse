"""Evaluate local integrity with a separately validated rehydrated inventory.

This supplements the existing evaluator. It cannot authorize any external gate.
"""
import argparse
from collections import Counter
import datetime as dt
import json
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/readiness'))
from evaluate import evaluate, load, sha, source_identity, timestamp
from ci_regression import committed_identities, validate as validate_ci
from validate_offline import validate as validate_focused
from audit_historical_references import MATRIX, retained
from build_current_report import verify_hosted

DIRECTORY = 'docs/residual-closure'
FOCUSED = DIRECTORY + '/focused-rehydrated.json'
AUDIT = DIRECTORY + '/historical-audit.json'
RECEIPT = 'docs/current-source-closure/ci-regression.json'


def validate_inventory(root, report, audit, identity, now, max_age, *, audit_path=AUDIT):
    if (report.get('schemaVersion') != 1 or report.get('scope') != 'local-disposable-rehydrated' or
            report.get('cleanupVerified') is not True or
            report.get('sourceIdentityBeforeRun') != identity or report.get('sourceIdentityAfterRun') != identity or
            committed_identities(root, report['sourceCommit'])[0] != identity or
            report.get('historicalAuditSha256') != sha(root / audit_path)):
        raise ValueError('Focused source, cleanup or audit binding mismatch')
    start, end = timestamp(report['startUtc']), timestamp(report['endUtc'])
    if not start <= end <= now or (now - end).total_seconds() > max_age:
        raise ValueError('Focused inventory is stale or has an invalid interval')
    validate_focused(report)
    for check in report['checks']:
        if (check.get('skipped') != 0 or not re.fullmatch('[0-9a-f]{64}', check.get('outputSha256', '')) or
                not start <= timestamp(check['startUtc']) <= timestamp(check['endUtc']) <= end):
            raise ValueError('Incomplete focused check evidence')
    matrix_path = root / MATRIX
    manifest = load(root / 'docs/evidence/historical-recovery-fd6a804/manifest.json')
    pinned = next(f['sha256'] for f in manifest['files'] if f['path'] == 'recovery-matrix.json')
    if sha(matrix_path) != pinned:
        raise ValueError('Historical matrix differs from its sealed manifest')
    refs = load(matrix_path)['references']
    rows = audit['references']
    if len(refs) != 7 or len(rows) != 7 or len({r['target'] for r in rows}) != 7:
        raise ValueError('Historical reference inventory incomplete')
    for ref, row in zip(refs, rows):
        anchors = ({'RUN-SHA256SUMS.txt': ref['runManifestSha256'],
                    'SOURCE-SHA256SUMS.txt': ref['sourceManifestSha256']} if 'runManifestSha256' in ref else
                   {'manifest.json': ref['manifestSha256']} if 'manifestSha256' in ref else {'file': ref['sha256']})
        expected_count = (ref['runEntriesVerified'] + ref['sourceEntriesVerified'] if 'runManifestSha256' in ref
                          else ref.get('entriesVerified', 1))
        if (row['target'] != ref['target'] or row['anchors'] != anchors or
                row['verifiedMemberCount'] != expected_count or
                row['disposition'] != 'RETAINED_BYTES_MATCH_RECORDED_HASHES'):
            raise ValueError('Historical reference evidence mismatch')
    return True


def evaluate_residual(retained_root=None):
    now = dt.datetime.now(dt.timezone.utc)
    identity = source_identity(ROOT)
    registry = load(ROOT / 'ops/readiness/requirements.json')
    receipt = load(ROOT / RECEIPT)
    validate_ci(ROOT, receipt, identity)
    verify_hosted(receipt)
    max_age = registry['localAnchor']['runMaxAgeSeconds']
    if not 0 <= (now - timestamp(receipt['endUtc'])).total_seconds() <= max_age:
        raise ValueError('CI receipt expired')
    report, audit = load(ROOT / FOCUSED), load(ROOT / AUDIT)
    validate_inventory(ROOT, report, audit, identity, now, max_age)
    if retained_root:
        for ref in load(ROOT / MATRIX)['references']:
            retained(ref, retained_root.resolve())
    results = evaluate(ROOT, registry, load(ROOT / 'ops/readiness/current-evidence.json'), identity, now)
    if any(r['status'] == 'FAILED' for r in results):
        raise ValueError('Baseline evaluation failed')
    gate = next(r for r in results if r['id'] == 'evidence-and-release')
    definition = next(g for g in registry['gates'] if g['id'] == gate['id'])
    if gate['status'] != 'IMPLEMENTED_UNVERIFIED' or definition['kind'] != 'local' or not definition.get('offlineValidation'):
        raise ValueError('Unexpected baseline gate definition')
    gate.update(status='PASS_LOCAL', closure=None, artifacts=[RECEIPT, FOCUSED, AUDIT])
    gate['checks'].append('Complete focused inventory passed in a disposable checkout with hash-verified retained originals')
    # Only refresh dependency displays. No external or authority gate is promoted.
    by_id = {r['id']: r['status'] for r in results}
    for result in results:
        for dep in result['dependencies']:
            dep['status'] = by_id[dep['id']]
    return dict(schemaVersion=1, scope='supplemental-local-integrity', evaluatedAt=now.isoformat(),
                sourceIdentity=identity, productionDecision='NO_GO',
                counts=dict(Counter(r['status'] for r in results)), gates=results,
                limitations=['Original evaluator and historical records remain unchanged.',
                             'Clean checkout lacks seven retained targets. Original execution custody is unestablished.',
                             'This result grants no target, owner, activation or release authorization.'])


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--retained-root', type=Path)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    result = evaluate_residual(args.retained_root)
    with args.output.open('xb') as stream:
        stream.write((json.dumps(result, indent=2) + '\n').encode())
    print('Supplemental local integrity verified; production NO_GO')
