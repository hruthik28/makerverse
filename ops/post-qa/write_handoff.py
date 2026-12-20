"""Render the unapproved external request handoff from reconciliation records."""
import argparse
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DETAILS = {
    'clock-target': ('Security dossier and local watermark tests', 'Record lineage, epoch, primary fencing, restart, nonregression and unavailable-authority observations. Production remains fenced.'),
    'cursor-target': ('Local cursor lifecycle tests and security dossier', 'Record key IDs and custodian roles, rotation, retained decrypt, revocation, nonce uniqueness and clock behavior. Never submit key bytes.'),
    'deployment-configuration': ('Redacted configuration validator and recovery dossier', 'Supply redacted deployment configuration, secret references, artifact digest, health, proxy, clock and cleanup observations.'),
    'migration-target': ('Reviewed migration catalog and disposable upgrade tests', 'Supply backup and migration reports with catalog hash, ordered migration identities, compatibility, irreversible review and cleanup.'),
    'od07-owner': ('Resource dossier and local resource-summary.json', 'Record approval, revision or rejection of each numerical limit after representative measurements. Bind the decision to the measurement manifest.'),
    'paper-activation': ('Paper owner review and private disposable tests', 'Obtain a separate explicit authorization for the exact runtime scope after readiness and applicable security gates.'),
    'paper-history': ('Historical Paper search and pinned hashes', 'Supply authentic original bytes matching 3075b2afc8a33a025a6129580f00b79d461bfebf1d2c153e6825dc5d863f65 with custody history. A formal limitation decision alone does not satisfy the current hash validator.'),
    'paper-owner': ('Paper owner review and private domain regression', 'Record the OD-PAPER-05 criterion-by-criterion disposition, including persistence, vectors, recovery, resources and security. Keep activation separate.'),
    'proxy-target': ('Local proxy resolver tests and security dossier', 'Record reviewed peer CIDRs, sanitized duplicate headers, direct-access denial and correlated ingress-to-application requests.'),
    'recovery-target': ('Disposable cross-cluster restore and recovery dossier', 'Supply backup digest, isolated restore, schema and data integrity, ownership, privileges, measured RPO/RTO, monitoring and cleanup.'),
    'release': ('Acceptance evaluator and release criteria', 'Obtain separate scoped release authorization only after all applicable prerequisites pass.'),
    'resource-policy-comparison': ('Local benchmark summaries and candidate-limit dossier', 'Compare authenticated representative measurements with separately approved limits for the same environment. Record violations and resource accounting.'),
    'resource-target': ('Local resource collector and repeated synthetic measurements', 'Record environment, representative workload, correctness, latency, memory accounting, concurrency, admission and cleanup.'),
    'rollback-target': ('Disposable failure-path tests and recovery dossier', 'Supply isolated restore or rollback, irreversible-operation review, measured objectives, monitoring and cleanup.'),
    'security-target': ('Local security verification and findings dossier', 'Record target authentication, sessions, CSRF, ownership, rate limits, privileges, custody and findings disposition with redacted evidence.'),
    'shared-assistance': ('Scoped studio contracts and Paper/shared dossier', 'Obtain named studio scope, resource limits and confirmation behavior, then implement and verify only the authorized slice.'),
    'shared-workflow': ('Private revision protocol and Paper/shared dossier', 'Obtain scoped revision selection, conflict recovery, retention and deletion policy, then implement and verify ownership and failure paths.'),
    'visual-owner': ('Visual review index, prior captures and new QA accessibility captures', 'Record build, state, viewport, finding and explicit owner disposition for each applicable state. Manual accessibility protocol remains unexecuted.'),
}

parser = argparse.ArgumentParser()
parser.add_argument('package', type=Path)
args = parser.parse_args()
data = json.loads((args.package / 'external-handoff.json').read_text(encoding='utf-8'))
requests = data['requests']
if {r['gate'] for r in requests} != set(DETAILS):
    raise ValueError('Handoff inventory mismatch')
lines = ['# Post-QA external closure handoff', '',
         'All 18 requests remain unapproved. Existing local preparation is listed for each request. '
         'Use the controlled authority process in [the intake dossier](V1_INTAKE_CLOSURE_DOSSIER.md). '
         'Target submissions require named environment, bounded authorization, source identity, '
         'timestamp, expiry, hashed redacted observations and cleanup. Owner and authorization records '
         'require scoped signatures and an independently obtained trust-policy pin.', '']
for r in requests:
    local, detail = DETAILS[r['gate']]
    lines.extend([f"## {r['gate']}", '',
        f"**State** {r['blocker']}. **Responsible role** {r['responsible']}.", '',
        f"**Requirement** {r['requirement']}", '',
        f"**Required evidence** {detail}", '',
        f"**Format and provenance** {r['requiredFormatAndProvenance']}", '',
        f"**Local preparation** {local}. Preparation is documented. The required external action remains open.", '',
        f"**Handoff** [{Path(r['handoff']).name}]({Path(r['handoff']).name}). "
        f"**Validation** `{r['verificationCommand']}`.", ''])
lines.extend(['No owner identities, signatures, approvals or target results are supplied by this handoff.', ''])
(ROOT / 'docs/closure/POST_QA_EXTERNAL_HANDOFF_20261219.md').write_text('\n'.join(lines), encoding='utf-8')
