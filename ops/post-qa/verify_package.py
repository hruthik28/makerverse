"""Independently cross-check the recorded reconciliation and its pinned inputs."""
import argparse
import collections
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def read(path):
    return json.loads(path.read_text(encoding='utf-8-sig'))


def verify_ref(ref):
    path = (ROOT / ref['path']).resolve()
    if not path.is_relative_to(ROOT) or hashlib.sha256(path.read_bytes()).hexdigest() != ref['sha256']:
        raise ValueError('Reference mismatch: ' + ref['path'])
    return path


parser = argparse.ArgumentParser()
parser.add_argument('package', type=Path)
args = parser.parse_args()
p = args.package.resolve()
summary = read(p / 'summary.json')
graph = read(p / 'gate-reconciliation.json')
historical = read(verify_ref(graph['historicalEvaluation']))
current = read(verify_ref(graph['currentEvaluation']))
old = {g['id']: g['status'] for g in historical['gates']}
new = {g['id']: g['status'] for g in current['gates']}
rows = {g['id']: g for g in graph['gates']}
if len(old) != 43 or set(old) != set(new) or set(old) != set(rows) or len(graph['gates']) != 43:
    raise ValueError('Gate inventory mismatch')
for key, row in rows.items():
    if row['historicalStatus'] != old[key] or row['currentEvaluatorStatus'] != new[key]:
        raise ValueError('Gate disposition mismatch: ' + key)
    if row['qaSupplement']:
        for field in ('manifest', 'runRecord', 'regressionLog'):
            verify_ref(row['qaSupplement'][field])
if dict(collections.Counter(new.values())) != summary['gateCounts']:
    raise ValueError('Gate count mismatch')
handoff = read(p / 'external-handoff.json')
verify_ref(handoff['historicalRequests'])
if len(handoff['requests']) != 18 or len({r['gate'] for r in handoff['requests']}) != 18:
    raise ValueError('Request inventory mismatch')
for r in handoff['requests']:
    if r['blocker'] != old[r['gate']] or r['decision'] is not None or r['authorityReference'] is not None:
        raise ValueError('Request disposition mismatch: ' + r['gate'])
if summary['release'] != current['release'] or summary['release'] != 'FAILED' or graph['formalTransitions']:
    raise ValueError('Release or authority mismatch')
live = read(ROOT / 'ops/readiness/evidence.json')
before = read(p / 'authoritative-evidence-before.json')
registration = live.pop('supplementaryEvidence')
verify_ref(registration)
if live != before or registration['acceptanceEffect'] != 'none':
    raise ValueError('Authoritative evidence records changed')
registered = read(p / 'registered-preflight/evaluation.json')
if registered['gates'] != current['gates'] or registered['release'] != current['release']:
    raise ValueError('Registration changed evaluator dispositions')
print('VERIFIED 43 gate mappings, 18 unapproved requests, scoped QA references and preflight result')
