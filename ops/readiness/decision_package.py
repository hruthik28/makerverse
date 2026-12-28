"""Prepare unapproved decision requests from a preflight result."""
import argparse
import json
from pathlib import Path

from evaluate import ROOT, load, safe, sha
from blocker_inventory import inventory

HANDOFF = {
    'paper-owner': 'docs/closure/PAPER_OWNER_REVIEW.md',
    'paper-activation': 'docs/closure/PAPER_OWNER_REVIEW.md',
    'visual-owner': 'docs/closure/visual-review.md',
    'od07-owner': 'docs/closure/resource.md',
    'resource-target': 'docs/closure/resource.md',
    'cursor-target': 'docs/closure/SECURITY_TARGET_HANDOFF.md',
    'proxy-target': 'docs/closure/SECURITY_TARGET_HANDOFF.md',
    'security-target': 'docs/closure/SECURITY_TARGET_HANDOFF.md',
    'clock-target': 'docs/closure/SECURITY_TARGET_HANDOFF.md',
    'recovery-target': 'docs/CROSS_CLUSTER_RECOVERY_PROCEDURE.md',
    'release': 'docs/RELEASE_CRITERIA.md',
}
WORDING = {
    'visual-owner': 'I accept the identified implemented visual states for this build, with all findings and exceptions recorded.',
    'od07-owner': 'I approve the attached numerical OD-07 limits for the identified representative environment and workload, including the recorded exceptions.',
    'paper-owner': 'I approve the OD-PAPER-05 readiness disposition against each referenced criterion for this source identity.',
    'paper-activation': 'I separately authorize Paper runtime activation within the explicitly recorded scope after its prerequisites pass.',
    'shared-assistance': 'I authorize the attached bounded scope and resource contracts for shared assistance implementation.',
    'shared-workflow': 'I authorize the attached bounded scope for shared recovery and deletion implementation.',
    'release': 'I authorize the identified release within the recorded scope after all applicable gates are satisfied.',
}

parser = argparse.ArgumentParser()
parser.add_argument('--evaluation', type=Path, required=True)
parser.add_argument('--registry', type=Path, default=ROOT / 'ops/readiness/requirements.json')
parser.add_argument('--output', type=Path, required=True)
args = parser.parse_args()
evaluation = load(args.evaluation)
registry_data = load(args.registry)
governed = registry_data['schemaVersion'] in (2, 3)
registry = {g['id']: g for g in registry_data['gates']}
blockers = {b['id']: b for b in inventory()['blockers']}
results = {g['id']: g for g in evaluation['gates']}
def supporting(gate, visited):
    if gate in visited:
        return set()
    visited.add(gate)
    paths = set(results[gate]['artifacts'])
    for dependency in registry[gate].get('dependsOn', []):
        paths.update(supporting(dependency, visited))
    return paths

requests = []
for gate in evaluation['gates']:
    if gate['kind'] not in ('owner', 'authorization', 'target', 'provenance', 'resource-policy') and not (
            registry_data['schemaVersion'] == 3 and gate['id'] in
            ('paper-runtime', 'shared-assistance-implementation', 'shared-workflow-implementation')):
        continue
    if gate['status'] in ('PASS_TARGET', 'PASS_OWNER_APPROVED', 'PASS_LOCAL',
                          'PASS_DELEGATED', 'PASS_REBASELINED', 'NOT_APPLICABLE'):
        continue
    handoff = HANDOFF.get(gate['id'], 'docs/closure/BLOCKER_REGISTER.md')
    paths = supporting(gate['id'], set()) | {handoff}
    blocker = blockers[gate['id']]
    if governed:
        classification = ('OWNER_RELEASE_GRANT' if gate['id'] == 'release' else
                          'AI_EXECUTION' if gate['kind'] in ('owner', 'authorization') else
                          'TECHNICAL_EVIDENCE')
        requests.append(dict(gate=gate['id'], classification=classification,
                             currentStatus=gate['status'], closure=gate['closure'],
                             dependencies=gate['dependencies'], collectionAction=blocker['localAction'],
                             requiredEvidence=blocker['evidence'], verificationCommand=blocker['command'],
                             supportingArtifacts=[dict(path=p, sha256=sha(safe(ROOT, p))) for p in sorted(paths)]))
        continue
    wording = WORDING.get(gate['id']) or (('I authorize the separately scoped action for ' if gate['kind'] == 'authorization'
               else 'I approve the documented disposition for ' if gate['kind'] == 'owner'
               else 'I verify the referenced evidence for ') + gate['id'] + ', subject to its recorded prerequisites.')
    requests.append(dict(gate=gate['id'], kind=gate['kind'], currentStatus=gate['status'],
                         requirement=registry[gate['id']]['requirement'], handoff=handoff,
                         closure=gate['closure'], dependencies=gate['dependencies'],
                         responsibleAuthority=blocker['authority'], reason=blocker['reason'],
                         requiredEvidence=blocker['evidence'], collectionAction=blocker['localAction'],
                         verificationCommand=blocker['command'], proposedDecisionWording=wording,
                         supportingArtifacts=[dict(path=p, sha256=sha(safe(ROOT, p))) for p in sorted(paths)],
                         decision=None, authorityReference=None,
                         decidedAt=None, rationale=None))
result = dict(schemaVersion=1, sourceIdentity=evaluation['sourceIdentity'],
              registrySha256=evaluation['registrySha256'],
              evaluationSha256=sha(args.evaluation), requests=requests,
              intake='Controlled attestation schema and independently pinned trust policy required')
if governed:
    result['schemaVersion'] = 2
    result['workItems'] = result.pop('requests')
    result['intake'] = 'Scoped AI execution evidence and protected explicit release grant required'
with args.output.open('x', encoding='utf-8') as output:
    json.dump(result, output, indent=2)
    output.write('\n')
