# OD-PAPER-05 owner decision package

The [recovered historical snapshot](PAPER_PROVENANCE_RECOVERY_20270101.md)
matches the pinned original manifest's bytes. Its original execution custody
remains unresolved. The current registry and pinned manifest agree on the historical hash. This does not change the gate
disposition below.

Current status is NOT SATISFIED. This sheet records no decision and authorizes no activation.

## Current evidence disposition

### Technical recommendation

| Criterion | Recommendation | Scope |
| --- | --- | --- |
| Approved geometry and net vectors | PASS | Local deterministic tests and approved family crosswalk only. |
| Canonical bytes and validation | PASS | Local approved vectors and rejection tests only. |
| Historical provenance | NOT SATISFIED | The seventh snapshot's bytes match the pinned hash. Original execution custody or a signed formal exception remains required. |
| Atomic persistence and recovery | PASS | Disposable PostgreSQL evidence only. Hosted authority remains blocked. |
| Deterministic PDF and SVG | PASS | Local artifact tests only. Runtime activation is outside this result. |
| Security and ownership | PASS | Disposable session, CSRF and ownership tests only. |
| Target ingress and resource capacity | BLOCKED | Requires authorized target identity, ingress observations and OD-07 measurements. |
| Hosted runtime and activation | BLOCKED | Requires separate owner decisions and complete evidence. Keep runtime disabled. |

Overall recommendation is NOT SATISFIED. These scoped technical findings grant no product-owner disposition.

The [January regression](../evidence/acceptance-preauth-20270101.json) reran the disposable suite. The [detailed crosswalk](../PAPER_LOCAL_ACCEPTANCE.md) identifies the geometry, canonical vectors, persistence, export and security tests. The owner must review the original evidence manifests and the following remaining conditions.

| Criterion | Disposition and required evidence |
| --- | --- |
| Geometry, nets and fit | Local tests passed for the approved families, bounds and invalid inputs. Review the named vectors and numerical contract in the crosswalk. |
| Canonicalization | Local canonical byte and fingerprint vectors passed. The retained seventh snapshot matches the pinned hash. Record the execution association or a formal exception and the registry reconciliation reference. |
| Persistence and recovery | Disposable transaction, ownership, replay and recovery tests passed. Hosted clock and authorization remain fenced. Preserve the original recovery evidence. |
| Exports | Local deterministic PDF and SVG tests passed. Review actual artifact hashes in the historical manifests. General runtime routes remain disabled. |
| Security | Disposable authenticated and CSRF tests passed. Target ingress and key custody evidence remain outstanding under OR-05 and OR-08. |
| Resource limits | OD-07 numerical limits were approved. Target capacity and cancellation measurements require a separate bounded authorized window and candidate identity. |
| Activation | No activation decision is recorded. Request separate scoped authorization only after all applicable criteria are satisfied. |

## Evidence

Review [the Paper acceptance crosswalk](../PAPER_LOCAL_ACCEPTANCE.md), [completion report](../PAPER_COMPLETION_REPORT.md), [current gate report](../ACCEPTANCE_GATES_EXHAUSTION_20261219.md), and [current regression record](../evidence/acceptance-gates-20261219/regression-run.json). The current manifest contains evidence hashes.

| Requirement | Evidence and remaining question |
| --- | --- |
| Subtype, constraints and migrations | Disposable PostgreSQL schema and upgrade/rollback tests. Verify applicability to the proposed activation environment. |
| Canonical bytes, fingerprint and protected vectors | Paper canonicalizer and raw-input vector tests. Preserve the approved numerical and profile contract. |
| Atomic persistence, ownership and rollback | Paper persistence integration tests cover revision, subtype, head and receipt writes. |
| Recovery and replay | Interrupted admission, lost acknowledgement and exact replay tests. |
| Resource compatibility | Private synthetic workload and sheet/geometry bounds. Target capacity remains unverified under OD-07. |
| Route security and PostgreSQL | Disposable-only CREATE/SAVE tests cover session, CSRF/Origin, ownership, validation and replay. General runtime, UI and export routes remain gated. |

## Decision requested

The owner must assess the complete OD-PAPER-05 matrix and record an explicit disposition. Remaining questions include whether disposable route evidence satisfies the applicable readiness condition, whether resource compatibility requires additional target evidence, and which activation scope if any may be separately authorized. Keep the gate open if any required condition lacks evidence.

Suggested record fields for the controlled owner system

- Decision reference and reviewer identity
- Review timestamp and evidence manifest hash
- Each criterion and evidence reference
- Disposition and rationale
- Outstanding conditions and scope of any separate authorization

Leave the record unfilled until the authorized owner makes the decision. Satisfying readiness does not authorize ordinary runtime, Paper editor or export endpoints. Production deployment and release require separate decisions and security gates.

## Structured decision intake

The product owner supplies a signed `paper-owner` record with one hash-bound
JSON document. It contains schemaVersion 1, kind `paper-readiness-disposition`,
disposition `SATISFIED`, authorityReference, sourceIdentity, registrySha256,
criteria and unresolvedConditions (empty for a satisfied decision). Each
criterion contains gate, recordId, artifactSha256 and disposition `SATISFIED`.
The exact required gates are in `ops/readiness/paper_decisions.py`. Each
reference must match the evaluated gate record and its artifact. The graph
requires target security, ingress, clock, recovery and resource-policy evidence
as well as local Paper evidence and historical custody.

The deployment owner separately supplies a signed `paper-activation` record
with one hash-bound `paper-activation-scope` JSON document. It binds the
environment, source, commit, image, registry, time window, projectType PAPER,
explicit routes, stopConditions and recordId/recordSha256 references to the
approved limits, rollback evidence and Paper owner disposition. The intake
validates scope and dependencies only. It does not enable routes or deploy.
