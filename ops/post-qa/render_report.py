"""Render all evaluator dispositions from the recorded reconciliation."""
import argparse
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
parser = argparse.ArgumentParser()
parser.add_argument('package', type=Path)
args = parser.parse_args()
package = args.package.resolve()
relative = package.relative_to(ROOT).as_posix()
data = json.loads((package / 'gate-reconciliation.json').read_text(encoding='utf-8'))
summary = json.loads((package / 'summary.json').read_text(encoding='utf-8'))
lines = ['# Post-QA V1 acceptance reconciliation', '',
    '**Release remains blocked. The current deterministic preflight returned FAILED with exit 1.** '
    'The evaluator rejected the pinned regression evidence for 21 local gates because its source identity is older. '
    'The historical evaluation recorded PASS_LOCAL for those gates. Neither result grants release authority.', '',
    '## Evidence and scope', '',
    f"Source identity `{summary['sourceIdentity']}`. "
    'The [sealed QA manifest](evidence/qa-accessibility-20261219T132622Z/manifest.json) '
    'matches the supplied SHA-256 `6dd72651decf49a366c6bd2d7db02d4a0a1348f42b518be3699ee62ee1ac2d06`. '
    'Both Python and PowerShell verifiers passed for 99 files. The 262 source files and changed-file inventory '
    'were checked against current bytes or the sealed document snapshots. QA evidence is registered as '
    'supplementary in the [evidence graph](closure/POST_QA_EVIDENCE_GRAPH.json).', '',
    'The QA full regression passed 298 backend and 26 browser tests. Its application source stayed fixed, '
    'but the test harness changed during and after the full run. The final five focused tests passed. '
    'The evaluator requires a complete source-stable regression record and log for local acceptance. '
    'The QA run record cannot supply that contract. No regression was rerun in this campaign. '
    'An authorized future complete regression with matching before and after identities and operational '
    'probes can supply a new local evidence record. Do not relabel the QA run as such.', '',
    '## Gate reconciliation', '',
    'Historical status is the sealed external-closure evaluation. Current status is the actual default '
    'preflight. The 21 differences are source-evidence failures, not new product failures or formal owner '
    'dispositions. No formal gate transition was authorized. Every other gate retains its recorded state.', '',
    '| Gate | Historical | Current preflight | Reason |',
    '| --- | --- | --- | --- |']
for gate in data['gates']:
    lines.append(f"| {gate['id']} | {gate['historicalStatus']} | {gate['currentEvaluatorStatus']} | {gate['reason']} |")
lines.extend(['', '## Manual and external handoff', '',
    'The [manual protocol](closure/MANUAL_ACCESSIBILITY_PROTOCOL.md) covers real speech, keyboard, '
    'dialogs, announcements, native zoom and physical tablet use. All human-operated scenarios remain '
    'NOT EXECUTED. Automated QA provides scoped evidence only.', '',
    'The [18-request handoff](closure/POST_QA_EXTERNAL_HANDOFF_20261219.md) records required roles, '
    'formats, existing preparation and outstanding actions. No owner decisions or target observations '
    'were accepted. The historical Paper hash remains unmatched. A limitation decision alone cannot '
    'satisfy the current exact-hash provenance check.', '',
    '## Release preflight and boundaries', '',
    'The evaluator ran offline and returned exit 1. The 10 external-evidence, 3 owner-decision, '
    '4 authorization, 4 unsatisfied and 1 not-applicable states remain distinct. '
    'Production clock authority was never provisioned or contacted. The migration initializes the '
    'watermark FENCED and the runtime requires an already provisioned lineage. Paper integration '
    'defaults to false and its controller requires the disposable profile. These are source/configuration '
    'checks, not observations of a target environment.', '',
    f"[Evidence package]({relative.removeprefix('docs/')}/) contains the evaluator output, gate mapping, "
    'handoff, protocol, integrity checks and historical byte verification. No target connections, '
    'deployment, migrations, Paper activation or Git operations were performed.', ''])
(ROOT / 'docs/V1_POST_QA_RECONCILIATION_20261219.md').write_text('\n'.join(lines), encoding='utf-8')
