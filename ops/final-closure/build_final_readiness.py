"""Build a reporting-only gate inventory from a verified control-center result.

This does not evaluate, sign, promote or authorize any gate. Run the control
center with --verify-github first and retain its output and binding record.
"""
import argparse
from collections import Counter
import datetime as dt
import hashlib
import json
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'ops/readiness'))
from evaluate import source_identity, timestamp  # noqa: E402
from target_submission import REQUIRED as TARGET_CHECKS  # noqa: E402

STATUSES = {'PASS_LOCAL', 'PASS_TARGET', 'PASS_OWNER_APPROVED', 'NOT_APPLICABLE',
            'BLOCKED_EXTERNAL_EVIDENCE', 'BLOCKED_OWNER_DECISION', 'NOT_AUTHORIZED',
            'NOT_SATISFIED', 'IMPLEMENTED_UNVERIFIED', 'FAILED'}
SNAPSHOT_FILES = {'audit.json', 'focused.json', 'verification.json', 'ci-regression.json',
                  'evidence.json', 'manifest.json', 'control.json'}


def load(path):
    return json.loads(path.read_text(encoding='utf-8-sig'))


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def indexed(rows, key):
    result = {row[key]: row for row in rows}
    if len(result) != len(rows):
        raise ValueError('Duplicate gate ID')
    return result


def verify_snapshot(directory):
    if (directory / 'snapshot-manifest.json').is_symlink():
        raise ValueError('Reporting manifest must be a regular file')
    manifest = load(directory / 'snapshot-manifest.json')
    if (manifest.get('schemaVersion') != 1 or manifest.get('scope') != 'retained-readiness-report' or
            set(manifest['files']) != SNAPSHOT_FILES):
        raise ValueError('Unexpected reporting snapshot inventory')
    for name, expected in manifest['files'].items():
        path = directory / name
        if path.is_symlink() or not path.is_file() or sha(path) != expected:
            raise ValueError('Reporting snapshot hash mismatch')
    binding = load(directory / 'verification.json')
    focused = load(directory / 'focused.json')
    core = load(directory / 'manifest.json')
    control = load(directory / 'control.json')
    receipt = load(directory / 'ci-regression.json')
    core_names = SNAPSHOT_FILES - {'control.json', 'manifest.json'}
    if (binding['sourceCommit'] != manifest['sourceCommit'] or
            control['sourceCommit'] != manifest['sourceCommit'] or
            receipt['sourceCommit'] != manifest['sourceCommit'] or
            focused['sourceCommit'] != manifest['sourceCommit'] or
            control['sourceIdentity'] != binding['sourceIdentity'] or
            core.get('scope') != 'current-local-verification' or
            core.get('files') != {name: sha(directory / name) for name in core_names} or
            binding['receiptSha256'] != sha(directory / 'ci-regression.json') or
            focused['historicalAuditSha256'] != sha(directory / 'audit.json')):
        raise ValueError('Reporting snapshot binding mismatch')
    return manifest


def build(before, after, binding, registry, recipes, binding_sha, control_sha, max_age,
          evidence_prefix='docs/evidence/final-readiness-2336a9c'):
    previous = indexed(before['gates'], 'gateId')
    current = indexed(after['gates'], 'gateId')
    definitions = indexed(registry['gates'], 'id')
    if len(definitions) != 43 or previous.keys() != definitions.keys() or current.keys() != definitions.keys():
        raise ValueError('Incomplete governing gate inventory')
    if (after['supplemental']['status'] != 'VALID' or
            after['sourceCommit'] != binding['sourceCommit'] or
            after['sourceIdentity'] != binding['sourceIdentity'] or
            binding['scope'] != 'github-authenticated-main-ci-and-review' or
            binding['conclusion'] != 'success'):
        raise ValueError('Verified source-bound control result required')
    rows = []
    for gid, definition in sorted(definitions.items()):
        old, new = previous[gid], current[gid]
        status = new['originalDisposition']
        if status not in STATUSES or old['originalDisposition'] not in STATUSES:
            raise ValueError('Unknown gate disposition')
        if new['requirement'] != definition['requirement'] or new['kind'] != definition['kind']:
            raise ValueError('Control result differs from governing requirement')
        recipe = recipes.get(gid, {})
        closed = status in {'PASS_LOCAL', 'PASS_TARGET', 'PASS_OWNER_APPROVED', 'NOT_APPLICABLE'}
        supplemental_local = gid == 'evidence-and-release' and new['supplementalDisposition'] == 'PASS_LOCAL'
        kind = definition['kind']
        if closed:
            route = 'recorded-scope' if status == 'NOT_APPLICABLE' else 'local-or-accepted'
        elif supplemental_local:
            route = 'local-supplemental-only'
        elif kind == 'resource-policy':
            route = 'authenticated-target-and-owner-comparison'
        elif kind == 'target':
            route = 'authorized-target'
        elif kind in {'owner', 'authorization'}:
            route = 'accountable-decision'
        elif kind == 'provenance':
            route = 'historical-custody'
        elif definition.get('implemented') is False:
            route = 'separately-authorized-implementation'
        else:
            route = 'local-investigation'
        rows.append(dict(id=gid, requirement=definition['requirement'],
            criterion=definition.get('criterion'), governingSource=definition.get('source'),
            kind=kind, dependencies=definition.get('dependsOn', []),
            requiredTargetChecks=sorted(TARGET_CHECKS.get(gid, [])),
            before=old['originalDisposition'], disposition=status,
            supplementalBefore=old['supplementalDisposition'], supplementalDisposition=new['supplementalDisposition'],
            classification=route, locallyClosable=route in {'local-supplemental-only', 'local-investigation'},
            authority=recipe.get('permission', new['authorityType']),
            availableEvidence=new['checks'],
            evidenceFiles=([evidence_prefix + '/' + name for name in
                            (('ci-regression.json', 'verification.json', 'focused.json', 'audit.json')
                             if supplemental_local else ('ci-regression.json', 'verification.json'))]
                           if status == 'PASS_LOCAL' or supplemental_local else []),
            evidenceLocation=(evidence_prefix + '/control.json' if status == 'PASS_LOCAL' or supplemental_local
                              else None),
            freshness=('Verified at ' + after['evaluatedAt'] if status == 'PASS_LOCAL' or supplemental_local
                       else 'No current acceptance evidence established' if not closed else 'Scope decision'),
            missing=None if closed else new['externalAction'],
            nextAction=('Refresh source-bound evidence when stale.' if status == 'PASS_LOCAL' else
                        'Preserve the recorded scope decision.' if status == 'NOT_APPLICABLE' else new['externalAction']),
            requiredInput=new['requiredInput'], expectedEvidence=new['expectedEvidence'],
            safety=new['safetyPreconditions'], procedure=new['procedureReference'],
            verificationCommand=(('python -B ops/readiness/ci_regression.py RECEIPT_JSON'
                                  if status == 'PASS_LOCAL' else
                                  'python -B ops/go-campaign/evaluate_current_supplemental.py --directory EVIDENCE_DIRECTORY --verify-github --output NEW_OUTPUT_JSON')
                                 if status == 'PASS_LOCAL' or supplemental_local else new['validationCommand'])))
    if any(row['classification'] == 'local-investigation' for row in rows):
        raise ValueError('Unresolved local investigation requires review')
    return dict(schemaVersion=1, scope='reporting-only-final-readiness',
        sourceCommit=after['sourceCommit'], sourceIdentity=after['sourceIdentity'],
        evaluatedAt=after['evaluatedAt'], productionDecision=after['productionDecision'],
        controlSha256=control_sha, bindingSha256=binding_sha, maxAgeSeconds=max_age,
        hosted=dict(ciRunId=binding['runId'], reviewRunId=binding['reviewRunId'],
                    ciInterval=binding.get('ciInterval'), reviewInterval=binding.get('reviewInterval'),
                    toolIdentity=binding['toolIdentity'], bindingToolIdentity=binding['bindingToolIdentity'],
                    artifacts=binding['artifacts']),
        counts=dict(Counter(row['disposition'] for row in rows)), gates=rows)


def main():
    p = argparse.ArgumentParser()
    for name in ('before', 'control', 'binding', 'output'):
        p.add_argument('--' + name, type=Path, required=True)
    p.add_argument('--evidence-package', type=Path, required=True)
    a = p.parse_args()
    registry = load(ROOT / 'ops/readiness/requirements.json')
    after = load(a.control)
    package = a.evidence_package.resolve()
    if not package.is_relative_to(ROOT.resolve()):
        raise ValueError('Repository reporting snapshot required')
    manifest = verify_snapshot(package)
    if (manifest['sourceCommit'] != after['sourceCommit'] or
            sha(package / 'control.json') != sha(a.control) or
            sha(package / 'verification.json') != sha(a.binding)):
        raise ValueError('Reporting snapshot differs from control inputs')
    age = (dt.datetime.now(dt.timezone.utc) - timestamp(after['evaluatedAt'])).total_seconds()
    if not 0 <= age <= registry['localAnchor']['runMaxAgeSeconds']:
        raise ValueError('Control result is stale or future-dated')
    if after['sourceIdentity'] != source_identity(ROOT):
        raise ValueError('Current source identity differs')
    subprocess.run(['git', 'merge-base', '--is-ancestor', after['sourceCommit'], 'HEAD'], cwd=ROOT, check=True)
    report = build(load(a.before), after, load(a.binding), registry,
                   load(ROOT / 'ops/external-acceptance/recipes.json')['gates'],
                   sha(a.binding), sha(a.control), registry['localAnchor']['runMaxAgeSeconds'],
                   package.relative_to(ROOT.resolve()).as_posix())
    with a.output.open('x', encoding='utf-8', newline='\n') as f:
        json.dump(report, f, indent=2, ensure_ascii=True, allow_nan=False)
        f.write('\n')


if __name__ == '__main__':
    main()
