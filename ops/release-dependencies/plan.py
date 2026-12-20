"""Export exact current target checks and dependency order without contacting a target."""
import argparse
import json
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/readiness'))
from evaluate import source_identity
from target_submission import REQUIRED
from capacity import digest, read, write


def build():
    registry = read(ROOT / 'ops/readiness/requirements.json')
    gates = {g['id']: g for g in registry['gates']}
    rows = []
    for name, checks in sorted(REQUIRED.items()):
        gate = gates[name]
        rows.append(dict(gate=name, requirement=gate['requirement'],
                         dependencies=gate.get('dependsOn', []), checks=sorted(checks),
                         evidenceKind='target', authorizationRequired=True))
    for name in ('od07-owner', 'resource-policy-comparison', 'paper-history', 'paper-owner',
                 'paper-activation', 'paper-runtime', 'release', 'shared-assistance',
                 'shared-assistance-implementation', 'shared-workflow', 'shared-workflow-implementation'):
        gate = gates[name]
        rows.append(dict(gate=name, requirement=gate['requirement'],
                         dependencies=gate.get('dependsOn', []), checks=[],
                         evidenceKind='separate-disposition', authorizationRequired=True))
    return dict(schemaVersion=1, sourceIdentity=source_identity(),
                registrySha256=digest(ROOT / 'ops/readiness/requirements.json'),
                targetExecutionAuthorized=False, gates=rows)


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', type=Path)
    args = parser.parse_args()
    if args.output:
        write(args.output, build())
    else:
        print(json.dumps(build(), indent=2))
