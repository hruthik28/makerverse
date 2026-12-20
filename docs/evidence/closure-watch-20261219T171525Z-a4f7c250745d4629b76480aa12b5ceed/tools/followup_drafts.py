"""Draft-only communication content for the registered V1 requests."""
from pathlib import Path
import os

from inspect_submission import ROOT

DETAILS = {
    'visual-owner': ('WP11 implemented-state visual acceptance', 'Review each applicable state, viewport and image hash against MVR-VIS-02. Record item findings and explicit acceptance, rejection or conditions.', 'V1_VISUAL_CLOSURE_DOSSIER.md'),
    'od07-owner': ('OD-07 numerical resource limits', 'Review authenticated target measurements and decide each limit, unit, environment, exception and workflow impact. Supply approved limits and a signed decision if approved.', 'V1_RESOURCE_CLOSURE_DOSSIER.md'),
    'paper-owner': ('OD-PAPER-05 readiness disposition', 'Record a criterion-level decision on subtype, canonical bytes, persistence, replay, security and resources. Identify unresolved conditions. Runtime activation needs a separate authorization.', 'PAPER_OWNER_REVIEW.md'),
    'clock-target': ('Trusted clock authority evidence', 'Provide authorized isolated observations of lineage, epoch, fencing, restart nonregression and unavailable-authority behavior, with cleanup.', 'SECURITY_TARGET_HANDOFF.md'),
    'cursor-target': ('OR-05 cursor key evidence', 'Provide key custody, rotation, revocation, retained decryption, nonce uniqueness and clock observations with redacted evidence and cleanup.', 'SECURITY_TARGET_HANDOFF.md'),
    'security-target': ('OR-05 target security evidence', 'Provide scoped authentication, session, reset, CSRF, ownership, rate-limit, redaction, privilege and key controls evidence with findings disposition.', 'SECURITY_TARGET_HANDOFF.md'),
    'proxy-target': ('OR-08 proxy access evidence', 'Provide reviewed immediate-peer ranges, header overwrite observations, denied direct access and correlated ingress request paths in the authorized environment.', 'SECURITY_TARGET_HANDOFF.md'),
    'deployment-configuration': ('WP14 deployment configuration evidence', 'Provide redacted artifact integrity, configuration, secret references, dependency health, proxy and clock observations for the authorized environment.', 'V1_RECOVERY_CLOSURE_DOSSIER.md'),
    'migration-target': ('WP13 migration evidence', 'Provide isolated migration ordering, compatibility, backup integrity, application compatibility, irreversible-operation review and cleanup reports.', 'V1_RECOVERY_CLOSURE_DOSSIER.md'),
    'recovery-target': ('WP13 recovery evidence', 'Provide distinct cluster identities, backup integrity, restore, schema, data, privileges and measured RPO/RTO with cleanup evidence.', 'V1_RECOVERY_CLOSURE_DOSSIER.md'),
    'rollback-target': ('WP14 rollback evidence', 'Provide isolated restore and rollback observations, backup and catalog hashes, irreversible review, monitoring, RPO/RTO and cleanup.', 'V1_RECOVERY_CLOSURE_DOSSIER.md'),
    'resource-target': ('WP12 representative resource evidence', 'Provide repeated CSV and PDF sequential and concurrent measurements, correctness, memory accounting, workload identity and cleanup. Include deployed-service boundaries and saturation observations.', 'V1_TARGET_COLLECTION_PROCEDURES.md'),
    'resource-policy-comparison': ('OD-07 resource comparison', 'Provide the authenticated target resource manifest and separately approved limits for the same environment, with signed references for both and the comparison result.', 'V1_RESOURCE_CLOSURE_DOSSIER.md'),
    'paper-history': ('Historical Paper source provenance', 'Supply the authentic retained source bytes matching the seventh recorded SHA-256 and a custody reference. If unavailable, record the limitation through the owner process.', 'V1_PAPER_SHARED_CLOSURE_DOSSIER.md'),
    'paper-activation': ('Separate Paper activation authorization', 'After readiness and applicable security prerequisites, record an explicit bounded activation decision covering environment, routes, limits and rollback. Keep activation disabled until authorized.', 'V1_PAPER_SHARED_CLOSURE_DOSSIER.md'),
    'shared-assistance': ('Shared assistance scope decision', 'Decide named studio scope, versioned templates, bounded suggestions, confirmation and resource contracts. Supply a signed scoped authorization before implementation.', 'V1_PAPER_SHARED_CLOSURE_DOSSIER.md'),
    'shared-workflow': ('Shared workflow scope decision', 'Decide revision recovery, concurrency, receipts and irreversible deletion policy for named studios. Supply a signed scoped authorization before implementation.', 'V1_PAPER_SHARED_CLOSURE_DOSSIER.md'),
    'release': ('Separate V1 release authorization', 'After every applicable dependency is satisfied, record the explicit scoped release decision through the authorized owner process. Keep release blocked until then.', '../V1_ACCEPTANCE_MODEL.md'),
}


def draft(row, prefix=''):
    subject, request, doc = DETAILS[row['id']]
    validation = ('Supply the scoped signed owner or authorization attestation through the controlled authority process.'
                  if row['kind'] in ('owner', 'authorization') else
                  'Supply a redacted, source-bound package with hashes, authorization and the applicable verified attestation or custody record.')
    return (f"## {row['id']}\n\nTo {row['responsibleAuthority']}\n\nSubject — {subject}\n\n"
            f"Please review the outstanding {subject} request. {row['blocker']}\n\n"
            f"{request}\n\n{validation} Follow the [criterion matrix]({prefix}V1_CRITERION_VALIDATION_MATRIX.md) "
            f"and [{doc}]({prefix}{doc}).\n\nPlease confirm the responsible review channel and provide the decision, "
            "evidence or a documented blocker through the controlled intake process. No approval or deadline is assumed.\n")


def render(tracker):
    if set(DETAILS) != {r['id'] for r in tracker['requests']}:
        raise ValueError('Draft coverage differs from request inventory')
    return '\n'.join(draft(row) for row in tracker['requests'])


def write_drafts(tracker, output):
    output = Path(output).resolve()
    output.mkdir(parents=True, exist_ok=False)
    render(tracker)
    try:
        prefix = os.path.relpath(ROOT / 'docs/closure', output).replace('\\', '/') + '/'
    except ValueError:
        prefix = (ROOT / 'docs/closure').as_uri() + '/'
    for row in tracker['requests']:
        with (output / (row['id'] + '.md')).open('x', encoding='utf-8') as stream:
            stream.write(draft(row, prefix))
    return len(tracker['requests'])


def write_escalations(report, output):
    """Prepare unsent drafts only for candidates supported by recorded sends."""
    candidates = set(report['escalationCandidates'])
    rows = [row for row in report['requests'] if row['id'] in candidates]
    if len(rows) != len(candidates) or any(not row.get('issuedAt') for row in rows):
        raise ValueError('Escalation requires a recorded send for each candidate')
    output = Path(output).resolve()
    output.mkdir(parents=True, exist_ok=False)
    for row in rows:
        subject = DETAILS[row['id']][0]
        content = (f"# Unsent escalation draft for {subject}\n\n"
                   f"To {row['responsibleAuthority']}\n\n"
                   f"The request was recorded as sent on {row['issuedAt']}. "
                   "Please confirm the review status, responsible channel and any blocking dependency. "
                   "Provide the decision or evidence through the controlled intake process. "
                   "Escalation requires authorization before sending.\n")
        with (output / (row['id'] + '.md')).open('x', encoding='utf-8') as stream:
            stream.write(content)
    return len(rows)
