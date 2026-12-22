"""Render the governing gate register with the sealed historical dispositions."""
import argparse
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def read(name):
    return json.loads((ROOT / name).read_text(encoding='utf-8-sig'))


def render():
    registry = read('ops/readiness/requirements.json')['gates']
    blockers = {b['id']: b for b in read('ops/readiness/blockers.json')['blockers']}
    historical = read('docs/current-source-closure/readiness.json')
    statuses = {g['id']: g['finalDisposition'] for g in historical['gates']}
    lines = [
        '# Governing gate register', '',
        'Generated from the original registry and blocker definitions. The dispositions below',
        'are the sealed historical assessment, bound to `' + historical['sourceIdentity'] + '`.',
        'They do not establish acceptance for a changed source tree. Run',
        '`python -B ops/go-campaign/readiness.py --output NEW_FILE` for a live original-evaluator',
        'assessment. It grants no approval. The supplemental evaluator has separate requirements.', '',
    ]
    for gate in registry:
        b = blockers.get(gate['id'], {})
        lines.extend([
            '## ' + gate['id'], '',
            '- Requirement: ' + gate['requirement'],
            '- Source: ' + gate.get('source', 'ops/readiness/requirements.json#' + gate['id']),
            '- Historical disposition: ' + statuses[gate['id']],
            '- Kind: ' + gate['kind'],
            '- Implementation: ' + gate.get('implementation', b.get('localAction', 'See closure test')),
            '- Criterion: ' + gate.get('criterion', gate['closure']),
            '- Evidence: ' + b.get('evidence', gate['closure']),
            '- Authority: ' + b.get('authority', 'See governing requirement'),
            '- Dependencies: ' + (', '.join(gate.get('dependsOn', [])) or 'None recorded'),
            '- Closure test: ' + gate['closure'],
            '- Verification: ' + b.get('command', 'Run source-bound regression and original evaluator'),
            '- Tests: ' + (', '.join(gate.get('tests', []) + gate.get('browserTests', [])) or 'See closure test'),
            '',
        ])
    return '\n'.join(lines)


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    if args.check:
        if (ROOT / 'docs/GO_GATE_REGISTER.md').read_text(encoding='utf-8-sig') != render():
            raise SystemExit('Gate register differs from governing definitions')
        print('Gate register verified')
    else:
        print(render(), end='')
