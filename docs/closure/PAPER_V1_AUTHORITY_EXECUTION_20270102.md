# Paper V1 — authority and execution matrix

Paper stays in V1. This package is unsigned and grants no permission. The
protected runtime and hosted writes remain disabled. Use the independently
pinned [intake procedure](FINAL_AUTHORITY_INTAKE_CHECKLIST.md) for actual records.

| Order | Authority | Required receipt and evidence |
| --- | --- | --- |
| 1 | Evidence custodian | `paper-history` original custody. Supply the pinned snapshot, disposition, structured original-execution statement and original execution evidence. Bind historical hash, Git blob, source, registry, authority and registry-reconciliation reference. An unassociated blob is insufficient. |
| 1 alternative | Product owner | `paper-history` formal exception. Supply the snapshot, disposition and structured exception with exceptionReference, rationale, risk and compensatingControls. Include the required registry reconciliation reference; the current registry matches the pinned manifest. The signed owner role must match the exception path. |
| 2 | Database custodian and clock authority | Separate `acceptance-ssl`, `acceptance-session-affinity`, `clock-lineage-authorization` and `clock-provisioning-authorization` records. Verify protected recovery and both TLS legs before guarded single-use provisioning. Capture fencing and restart observations under `clock-target`. |
| 3 | Key custodian and deployment security owner | Separately authorize and verify `cursor-target`, `proxy-target` and `security-target`. Capture actual key custody, rotation, revocation, nonce behavior, trusted peer/header handling, direct-access denial, CSRF and ownership. |
| 4 | Database custodian and environment operator | `recovery-target`, `migration-target` and `rollback-target`. Verify backup integrity, isolated restoration, migration compatibility, ownership, privileges, recovery objectives and irreversible-operation stop conditions. |
| 5 | Deployment owner and environment operator | `deployment-configuration` and `resource-target` with candidate identity and bounded approved window. Collect sequential and concurrent CSV/PDF, correctness, fingerprints, memory, cancellation, saturation and recovery observations against all ten approved OD-07 limits. `od07-owner` supplies the scoped limit disposition; `resource-policy-comparison` is derived. |
| 6 | Product owner | `paper-owner` signed OD-PAPER-05 criterion disposition. Each required criterion references a gate record and artifact SHA-256. Unresolved conditions prevent SATISFIED. |
| 7 | Deployment owner | Separate `paper-activation` authorization after all dependencies pass. Bind environment, commit, image, registry, Paper routes, window, limits, rollback, owner disposition and stop conditions. Intake does not activate anything. |

## Receipt handling

The exact role and check inventory is in
[authority-contracts.json](../../ops/readiness/authority-contracts.json).
Target observations require independently signed same-gate execution
authorization and a candidate-bound target submission. Retain the original
observations and their hashes. Follow the signed scope and stop conditions.
Use the [Paper decision contract](PAPER_OWNER_REVIEW.md) for the owner and
activation document shapes. The [provenance validator](../../ops/readiness/evaluate.py)
requires the original-custody or exception documents described in
[the provenance review](PAPER_PROVENANCE_REVIEW_20270101.md).

The security administrator must independently install the trust pin and keys.
The time authority supplies a fresh challenge-bound proof. Retain the journal
checkpoint independently. Reject expired, replayed, mismatched or unsigned
records. No receipt authorizes hosted execution by itself. Stop on a failed
recovery, identity, TLS, clock, scope or security check. No automatic rollback
of a committed clock transition is permitted.
