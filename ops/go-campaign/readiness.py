"""Read-only readiness reporting. This tool cannot authorize or deploy anything."""
import argparse
from collections import Counter
import datetime as dt
import json
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/readiness'))
from evaluate import evaluate, load, registry_identity, safe, source_identity  # noqa: E402
from ci_regression import committed_identities, working_tool_identity  # noqa: E402

ENVIRONMENT = {
    'local': 'Source-bound local or disposable hosted regression',
    'target': 'Authorized target environment with independent attestation',
    'owner': 'Accountable owner decision',
    'authorization': 'Explicit scoped authorization',
    'provenance': 'Original historical custody and repository references',
    'applicability': 'Recorded applicability decision',
    'resource-policy': 'Authorized target measurements and accountable numerical decision',
}


def verify_checkout(root):
    status = subprocess.check_output(['git', 'status', '--porcelain', '--untracked-files=all'], cwd=root)
    if status:
        raise ValueError('A clean checkout is required')
    commit = subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=root, text=True).strip()
    identity, tools = committed_identities(root, commit)
    if identity != source_identity(root) or tools != working_tool_identity(root):
        raise ValueError('Committed source or tooling identity mismatch')
    return commit


def inventory(root=ROOT, now=None, evidence_path='ops/readiness/current-evidence.json'):
    now = now or dt.datetime.now(dt.timezone.utc)
    registry = load(root / 'ops/readiness/requirements.json')
    evidence = load(safe(root, evidence_path))
    blockers = {b['id']: b for b in load(root / 'ops/readiness/blockers.json')['blockers']}
    identity = source_identity(root)
    results = evaluate(root, registry, evidence, identity, now)
    definitions = {g['id']: g for g in registry['gates']}
    rows = []
    for result in results:
        gate = definitions[result['id']]
        blocker = blockers.get(result['id'], {})
        rows.append({
            'id': gate['id'],
            'requirement': gate['requirement'],
            'source': gate.get('source', 'ops/readiness/requirements.json#' + gate['id']),
            'registryReference': 'ops/readiness/requirements.json#' + gate['id'],
            'kind': gate['kind'],
            'criterion': gate.get('criterion', gate['closure']),
            'implementation': gate.get('implementation', blocker.get('localAction', 'See governing closure requirement')),
            'tests': gate.get('tests', []),
            'browserTests': gate.get('browserTests', []),
            'status': result['status'],
            'checks': result['checks'],
            'dependencies': result['dependencies'],
            'evidenceRequired': blocker.get('evidence', gate['closure']),
            'environment': ENVIRONMENT[gate['kind']],
            'authority': blocker.get('authority', 'Accountable authority' if gate['kind'] in
                                    ('owner', 'authorization', 'target', 'resource-policy') else 'See governing requirement'),
            'closureTest': gate['closure'],
            'automation': blocker.get('command', 'Run the listed source-bound tests and original evaluator'),
            'references': blocker.get('references', []),
            'remaining': result['closure'],
        })
    return {
        'schemaVersion': 1,
        'scope': 'informational-original-evaluator',
        'evaluatedAt': now.isoformat(),
        'sourceCommit': subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=root, text=True).strip(),
        'sourceIdentity': identity,
        'registrySha256': registry_identity(registry),
        'selectedEvidence': evidence_path,
        'productionDecision': 'NO_GO',
        'counts': dict(Counter(r['status'] for r in rows)),
        'gates': rows,
        'limitations': ['No authority records are supplied by this tool.',
                        'The original evaluator governs release. This report grants no authorization.',
                        'A dirty working tree is not an exact committed-source receipt.'],
    }


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', type=Path, required=True, help='New report file outside sealed evidence')
    parser.add_argument('--evidence', default='ops/readiness/current-evidence.json')
    parser.add_argument('--require-clean', action='store_true')
    args = parser.parse_args()
    if args.require_clean:
        verify_checkout(ROOT)
    report = inventory(evidence_path=args.evidence)
    with args.output.open('x', encoding='utf-8', newline='\n') as stream:
        json.dump(report, stream, indent=2, ensure_ascii=False)
        stream.write('\n')
    print('Production decision: NO_GO')
    print(json.dumps(report['counts'], sort_keys=True))
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
