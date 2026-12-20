"""Render a current-source handoff from a verified canonical evaluation."""
import argparse
import json
from pathlib import Path
import sys

from current_baseline import ROOT, resolve
from followup import load_tracker, replay, status_report, EVENTS
import datetime as dt

sys.path.insert(0, str(ROOT / 'ops/readiness'))
from verify_evidence import verify
from evaluate import source_identity

OWNER = {'visual-owner', 'od07-owner', 'paper-owner'}
AUTH = {'paper-activation', 'shared-assistance', 'shared-workflow', 'release'}
ORGANIZATION = {'paper-history'}
PENDING_WORK = {'paper-runtime': 'paper-activation',
                'shared-assistance-implementation': 'shared-assistance',
                'shared-workflow-implementation': 'shared-workflow'}


def load(path):
    return json.loads(path.read_text(encoding='utf-8-sig'))


def category(gate):
    if gate in OWNER:
        return 'Authorized owner decision'
    if gate in AUTH or gate in PENDING_WORK:
        return 'Not authorized'
    if gate in ORGANIZATION:
        return 'External organization or custodian'
    return 'External target environment or authorized operator'


def cell(value):
    return str(value).replace('|', '\\|').replace('\n', ' ')


def render():
    campaign, pin, identity = resolve()
    if identity != source_identity():
        raise ValueError('Current source differs from the canonical campaign')
    verify(campaign / 'manifest.json')
    evaluation = load(campaign / 'evaluation/evaluation.json')
    inventory = {r['id']: r for r in load(campaign / 'blocker-inventory.json')['blockers']}
    gates = evaluation['gates']
    tracker = load_tracker()
    today = dt.datetime.now(dt.timezone.utc).date().isoformat()
    requests = status_report(tracker, replay(tracker, EVENTS, today), today)['requests']
    lines = ['# V1 final completion matrix', '', f'Source `{identity}`', '',
             f'Canonical manifest `{(campaign / "manifest.json").relative_to(ROOT).as_posix()}`', '',
             f'SHA-256 `{pin}`', '',
             'Dispositions come from the sealed evaluator. Local results apply to the recorded evaluation time. '
             'The historical blocker inventory is preserved. The classifications below clarify authorization dependencies.', '',
             '## All 43 gates', '', '| Gate | Disposition |', '| --- | --- |']
    if len(gates) != 43 or len(requests) != 18:
        raise ValueError('Unexpected gate or request inventory')
    lines += [f"| `{r['id']}` | {r['status']} |" for r in gates]
    lines += ['', '## Outstanding actions', '',
              'No outstanding item can be closed autonomously under the current authorization. '
              'Local implementation and testing of gated work become possible after the applicable authorization. '
              'Local tests and automation already completed are retained in the canonical package.', '']
    for gate in gates:
        gid = gate['id']
        if gate['status'] in ('PASS_LOCAL', 'PASS_TARGET', 'PASS_OWNER_APPROVED', 'NOT_APPLICABLE'):
            continue
        row = inventory[gid]
        reason, action, authority = row['reason'], row['closure'], row['authority']
        if gid in PENDING_WORK:
            reason = 'Implementation is withheld pending ' + PENDING_WORK[gid] + '.'
            action = 'Obtain the scoped authorization, then implement and verify the governed scope.'
        deps = ', '.join(row.get('dependsOn', [])) or 'None recorded'
        verification = row.get('command') or row.get('evidence') or 'Apply the governing evaluator'
        lines += [f'### {gid}', '', f'- Disposition and class — {gate["status"]}, {category(gid)}.',
                  f'- Root cause — {reason}', f'- Required action — {action}', f'- Dependencies — {deps}.',
                  f'- Responsible party — {authority or "Not recorded"}.',
                  f'- Verification — {verification}', '- Autonomous closure — No.', '']
    lines += ['## External request tracking', '',
              'Tracking states are administrative. Signed decisions and authenticated evidence are evaluated separately.', '',
              '| Request | Tracking state | Responsible authority | Next follow-up |', '| --- | --- | --- | --- |']
    for row in requests:
        lines.append('| ' + ' | '.join(cell(v) for v in (row['id'], row['status'], row['responsibleAuthority'],
                                                        row.get('nextFollowUp') or 'Not scheduled')) + ' |')
    lines += ['', 'See [request-specific drafts](closure/followup-drafts-v1/) and '
              '[target collection procedures](closure/V1_TARGET_COLLECTION_PROCEDURES.md). '
              'Use `followup.py report` for subsequent administrative activity.', '']
    return '\n'.join(lines)


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    path = args.output.resolve()
    if not path.is_relative_to(ROOT):
        parser.error('Output must be inside the workspace')
    with path.open('x', encoding='utf-8') as stream:
        stream.write(render())
