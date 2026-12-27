"""Read-only release-scope projection. Never authorizes deployment."""
import argparse
import json
from pathlib import Path
import sys

PAPER = frozenset({
    'paper-four-families-dimensions-and-topology', 'paper-cuts-folds-labels-and-instructions',
    'paper-sheet-fit-and-estimates', 'paper-pdf-and-svg-zip', 'paper-save-and-canonical-identity',
    'paper-persistence-and-security', 'paper-owner', 'paper-activation', 'paper-history', 'paper-runtime',
})
SHARED = frozenset({'shared-assistance', 'shared-workflow', 'shared-assistance-implementation',
                    'shared-workflow-implementation'})


def project_scope(report):
    """Preserve every authoritative result and classify only explicitly deferred gates."""
    rows = report['gates']
    ids = [row['id'] for row in rows]
    if len(ids) != len(set(ids)) or not (PAPER | SHARED | {'release'}) <= set(ids):
        raise ValueError('Incomplete or duplicate governing gate inventory')
    projected = []
    for row in rows:
        gate = row['id']
        scope = 'DEFERRED' if gate in PAPER else 'OUT_OF_SCOPE' if gate in SHARED else 'APPLICABLE'
        projected.append({'id': gate, 'scope': scope, 'authoritativeStatus': row['status'],
                          'dependencies': row.get('dependencies', [])})
    return {'scope': 'book-and-brick', 'sourceCommit': report['sourceCommit'],
            'sourceIdentity': report['sourceIdentity'], 'registrySha256': report['registrySha256'],
            'evaluatedAt': report['evaluatedAt'], 'productionDecision': 'NO_GO',
            'authorization': 'NOT_GRANTED', 'gates': projected}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    sys.path.insert(0, str(Path(__file__).resolve().parent))
    from readiness import inventory, verify_checkout, ROOT
    verify_checkout(ROOT)
    result = project_scope(inventory())
    with args.output.open('x', encoding='utf-8') as stream:
        json.dump(result, stream, indent=2)
        stream.write('\n')
    print('Book/Brick scope recorded; production remains NO_GO')


if __name__ == '__main__':
    main()
