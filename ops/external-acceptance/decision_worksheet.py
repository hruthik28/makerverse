"""Create unsigned decision worksheets. Never signs or authorizes decisions."""
import argparse
import json
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/readiness'))
from evaluate import load, source_identity

PAPER = ['subtype-and-constraints', 'canonical-bytes-and-fingerprints', 'atomicity-isolation-rollback',
         'recovery-and-replay', 'security-and-http', 'resource-compatibility', 'historical-custody']
LIMITS = ['page-default', 'page-maximum', 'json-body-bytes', 'studio-configuration-bytes', 'brick-placements',
          'export-bytes', 'export-deadline-seconds', 'concurrent-exports', 'rss-accounting-and-limit']


def worksheet(gate):
    registry = load(ROOT / 'ops/readiness/requirements.json')
    definitions = {g['id']: g for g in registry['gates']}
    if gate not in definitions or definitions[gate]['kind'] not in ('owner', 'authorization'):
        raise ValueError('An owner or authorization gate is required')
    criteria = PAPER if gate == 'paper-owner' else LIMITS if gate == 'od07-owner' else [definitions[gate]['closure']]
    return dict(schemaVersion=1, scope='unsigned-decision-worksheet', gate=gate,
                sourceCommit=subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=ROOT, text=True).strip(),
                sourceIdentity=source_identity(), dependencies=definitions[gate].get('dependsOn', []),
                environmentId=None, artifactDigest=None, configurationDigest=None, evidence=[],
                criteria=[dict(criterion=c, proposedValue=None, evidence=[], disposition='PENDING',
                               rationale=None, workflowConsequences=None) for c in criteria],
                authorityReference=None, decidedAt=None, decision=None, rationale=None,
                separateAuthorizationReference=None)


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--gate', required=True)
    p.add_argument('--output', type=Path, required=True)
    a = p.parse_args()
    try:
        data = worksheet(a.gate)
        with a.output.open('x', encoding='utf-8', newline='\n') as stream:
            json.dump(data, stream, indent=2)
            stream.write('\n')
        return 0
    except (ValueError, KeyError, OSError) as error:
        print('Worksheet rejected:', error, file=sys.stderr)
        return 1


if __name__ == '__main__':
    raise SystemExit(main())
