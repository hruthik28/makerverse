"""Compare the sealed version 1 evaluation with a fresh version 2 evaluation."""
import argparse
import json
from pathlib import Path

from evaluate import ROOT, load, safe, sha
from governance import OWNER3_SHA256

PREVIOUS = ROOT / 'docs/governance/previous-evaluation-1.json'
PREVIOUS_SHA256 = '8350b80db9ea9431d0024bec3cb7604e2d3539fa628b5b7cc46729a48971dc66'


def compare(evaluation):
    if sha(PREVIOUS) != PREVIOUS_SHA256:
        raise ValueError('Historical evaluation hash mismatch')
    old = load(PREVIOUS)
    registry = load(ROOT / 'ops/readiness/requirements.json')
    from evaluate import registry_identity
    if evaluation['registrySha256'] != registry_identity(registry):
        raise ValueError('Current registry mismatch')
    before = {g['id']: g for g in old['gates']}
    after = {g['id']: g for g in evaluation['gates']}
    if (len(before) != 43 or len(after) != 43 or set(before) != set(after)
            or len(old['gates']) != 43 or len(evaluation['gates']) != 43):
        raise ValueError('Gate inventory mismatch')
    return dict(policy='MAKERVERSE-AI-GOVERNANCE-3', ownerDecisionSha256=OWNER3_SHA256,
                historicalEvaluationSha256=PREVIOUS_SHA256,
                historicalSourceIdentity=old['sourceIdentity'],
                historicalRegistrySha256=old['registrySha256'],
                sourceIdentity=evaluation['sourceIdentity'], registrySha256=evaluation['registrySha256'],
                release=evaluation['release'], gates=[
                    dict(id=gid, previous=before[gid]['status'], current=after[gid]['status'],
                         dependencies=after[gid]['dependencies'], checks=after[gid]['checks'],
                         artifacts=[dict(path=name, sha256=sha(safe(ROOT, name)))
                                    for name in after[gid]['artifacts']])
                    for gid in sorted(after)])


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('evaluation', type=Path)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    report = compare(load(args.evaluation))
    report['evaluationSha256'] = sha(args.evaluation)
    args.output.write_text(json.dumps(report, indent=2) + '\n', encoding='utf-8')


if __name__ == '__main__':
    main()
