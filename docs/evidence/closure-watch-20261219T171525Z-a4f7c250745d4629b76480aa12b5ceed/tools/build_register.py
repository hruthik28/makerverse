"""Build the redacted request register from the pinned canonical campaign."""
import argparse
import json
from pathlib import Path
import sys

from inspect_submission import ROOT, requests
from current_baseline import resolve as resolve_baseline
from target_submission import REQUIRED

# Collection detail supplements the governing registry. It grants no authority.
DETAILS = {
    'clock-target': ('Demonstrate approved clock lineage and epoch, restart nonregression, and fail-closed behavior when authority is unavailable.', 'docs/closure/SECURITY_TARGET_HANDOFF.md'),
    'cursor-target': ('Demonstrate key custody, rotation, revocation, retained decryption, nonce uniqueness and trusted-clock behavior.', 'docs/closure/SECURITY_TARGET_HANDOFF.md'),
    'deployment-configuration': ('Verify the intended artifact, configuration, secret references, dependency health, proxy and clock against the authorized environment.', 'docs/closure/V1_RECOVERY_CLOSURE_DOSSIER.md'),
    'migration-target': ('Match the reviewed migration catalog and backup hash. Demonstrate compatibility and review irreversible operations in isolation.', 'docs/closure/V1_RECOVERY_CLOSURE_DOSSIER.md'),
    'od07-owner': ('Approve, revise or reject each candidate limit against authenticated target measurements and documented workflow consequences.', 'docs/closure/V1_RESOURCE_CLOSURE_DOSSIER.md'),
    'paper-activation': ('Record separate explicit activation scope after applicable readiness and security prerequisites. Approval of readiness alone grants no activation.', 'docs/closure/PAPER_OWNER_REVIEW.md'),
    'paper-history': ('Supply original bytes matching the recorded seventh hash with custody evidence. Record any limitation disposition separately.', 'docs/closure/PAPER_OWNER_REVIEW.md'),
    'paper-owner': ('Assess each OD-PAPER-05 readiness criterion and record a scoped disposition with unresolved conditions.', 'docs/closure/PAPER_OWNER_REVIEW.md'),
    'proxy-target': ('Verify trusted peers, forwarded-header sanitization, denied direct access and correlated request paths in the authorized network.', 'docs/closure/SECURITY_TARGET_HANDOFF.md'),
    'recovery-target': ('Verify isolated restore, integrity, schema, data, ownership, privileges and measured RPO/RTO against approved objectives.', 'docs/closure/V1_RECOVERY_CLOSURE_DOSSIER.md'),
    'release': ('Record a separate explicit release decision after every applicable prerequisite is satisfied.', 'docs/V1_ACCEPTANCE_MODEL.md'),
    'resource-policy-comparison': ('Compare authenticated target measurements with separately approved OD-07 limits using the resource comparison validator.', 'docs/closure/V1_RESOURCE_CLOSURE_DOSSIER.md'),
    'resource-target': ('Measure representative CSV and PDF workloads sequentially and concurrently, verify correctness and record memory accounting and cleanup.', 'docs/closure/resource.md'),
    'rollback-target': ('Demonstrate isolated recovery and rollback readiness, review irreversible operations and compare measured recovery with objectives.', 'docs/closure/V1_RECOVERY_CLOSURE_DOSSIER.md'),
    'security-target': ('Verify scoped authentication, session, CSRF, ownership, rate limits, redaction, privileges, key custody and findings disposition.', 'docs/closure/SECURITY_TARGET_HANDOFF.md'),
    'shared-assistance': ('Record explicit studio scope, versioned templates, bounded suggestions, confirmation and resource contracts before implementation.', 'docs/closure/V1_PAPER_SHARED_CLOSURE_DOSSIER.md'),
    'shared-workflow': ('Record scoped authorization for revision recovery and deletion, including concurrency, receipts and irreversible deletion policy.', 'docs/closure/V1_PAPER_SHARED_CLOSURE_DOSSIER.md'),
    'visual-owner': ('Review build-bound implemented states against MVR-VIS-02 and record item dispositions, findings and gaps.', 'docs/closure/V1_VISUAL_CLOSURE_DOSSIER.md'),
}

ROLES = {
    'target': ['target-submission', 'signed-attestation', 'redacted observation files and underlying evidence'],
    'owner': ['signed-attestation', 'scoped decision record and referenced evidence'],
    'authorization': ['signed-attestation', 'explicit authorizedAction and scoped conditions'],
    'provenance': ['historical-snapshot', 'custody and source record'],
    'resource-policy': ['resource-manifest', 'approved-limits', 'target-attestation', 'limit-attestation'],
}


def build():
    _, manifest_pin, _ = resolve_baseline()
    rows = requests()
    if set(rows) != set(DETAILS):
        raise ValueError('Request coverage changed')
    entries = []
    for gate, row in sorted(rows.items()):
        detail, reference = DETAILS[gate]
        if not (ROOT / reference).is_file():
            raise ValueError('Missing local reference: ' + reference)
        entries.append(dict(gate=gate, kind=row['kind'], status=row['currentStatus'],
                            acceptance=row['requiredEvidence'], collectionCriteria=detail,
                            responsibleAuthority=row['responsibleAuthority'], reason=row['reason'],
                            evidenceRoles=ROLES[row['kind']],
                            requiredTargetChecks=sorted(REQUIRED.get(gate, [])),
                            localReferences=[reference, row['handoff']],
                            governingValidation=row['verificationCommand'],
                            privacy='Redacted synthetic observations only. Keep secrets, personal data and original evidence in controlled custody.',
                            validation='Verify immutable hashes, source, authority, scope and time. Apply the governing evaluator and scoped validators. Preserve failed observations.',
                            decision=None))
    return dict(schemaVersion=1, sourceIdentity=__import__('evaluate').source_identity(),
                canonicalManifestSha256=manifest_pin, status='PENDING_EXTERNAL_INPUT', requests=entries)


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    with args.output.open('x', encoding='utf-8') as stream:
        json.dump(build(), stream, indent=2)
        stream.write('\n')
