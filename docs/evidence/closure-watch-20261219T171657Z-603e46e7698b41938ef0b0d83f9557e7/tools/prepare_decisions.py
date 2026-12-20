"""Create unsigned owner review drafts in a new directory."""
import argparse
import json
from pathlib import Path

from inspect_submission import ROOT, digest, read_json
from current_baseline import resolve as resolve_baseline
from evaluate import source_identity, registry_identity

SPECS = {
    'visual-owner': dict(requirement='WP11 / MVR-VIS-02',
        criteria=['Review each implemented state and viewport against the current build',
                  'Record image hash, criterion, finding and item disposition',
                  'Identify missing, historical and prototype-only states',
                  'Resolve required findings before approval'],
        references=['visual/report.json']),
    'od07-owner': dict(requirement='OD-07 resource limits',
        criteria=['Review authenticated target measurements and environment identity',
                  'Decide pagination, body, configuration and placement bounds',
                  'Decide artifact limits by studio, deadline and concurrency',
                  'Specify memory accounting, units, limits, exceptions and workflow impact',
                  'Record approved numerical limits in a separate environment-bound limits JSON'],
        references=['resource-summary.json']),
    'paper-owner': dict(requirement='OD-PAPER-05 readiness',
        criteria=['Subtype constraints and migration compatibility',
                  'Canonical bytes, fingerprints and protected vectors',
                  'Atomic persistence, ownership and rollback',
                  'Recovery and replay',
                  'Resource compatibility and remaining target limitations',
                  'Route security and PostgreSQL evidence',
                  'Record satisfied, changes required or insufficient evidence for every criterion'],
        references=['paper-history.json', 'regression-run.json']),
}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', required=True, type=Path)
    args = parser.parse_args()
    out = args.output.resolve()
    if not out.is_relative_to(ROOT):
        parser.error('Output must be inside the workspace')
    out.mkdir(parents=True, exist_ok=False)
    identity = source_identity()
    campaign, _, baseline_identity = resolve_baseline()
    if identity != baseline_identity:
        raise ValueError('Current source differs from the sealed campaign')
    registry_sha = registry_identity(read_json(ROOT / 'ops/readiness/requirements.json'))
    for gate, spec in SPECS.items():
        files = [campaign / 'manifest.json', *(campaign / name for name in spec['references'])]
        evidence = [dict(path=p.relative_to(ROOT).as_posix(), sha256=digest(p)) for p in files]
        draft = dict(schemaVersion=1, state='UNSIGNED_PENDING_OWNER', gate=gate,
                     requirement=spec['requirement'], sourceIdentity=identity, registrySha256=registry_sha,
                     reviewCriteria=[dict(criterion=c, disposition=None, rationale=None, evidence=[]) for c in spec['criteria']],
                     decisionRecord=dict(reference=None, authorityIdentity=None, authorityReference=None,
                                         reviewedAt=None, decision=None, rationale=None, conditions=[]),
                     localReferences=evidence,
                     attestationTemplate=dict(id=None, gate=gate, kind='owner', status=None,
                         sourceIdentity=identity, registrySha256=registry_sha, verifiedAt=None,
                         authorityReference=None, authorityIdentity=None, keyId=None,
                         decision=None, evidence=[], signature=None),
                     signingInstructions='Record the actual decision in the controlled authority system. Bind the completed review and all required evidence in a signed owner attestation. Approval requires APPROVED and PASS_OWNER_APPROVED.',
                     paperActivationAuthorized=False)
        (out / (gate + '.json')).write_text(json.dumps(draft, indent=2) + '\n', encoding='utf-8')
    print(out)


if __name__ == '__main__':
    main()
