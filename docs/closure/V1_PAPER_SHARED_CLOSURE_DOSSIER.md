# V1 Paper and shared-scope closure dossier

## Decision status

OD-PAPER-05 remains **NOT SATISFIED**. General Paper runtime, UI and export activation remain unauthorized. The disposable CREATE/SAVE integration authorization permits local evidence collection only. Shared assistance remains **NOT AUTHORIZED**. No decision or activation is recorded by this dossier. See [owner decisions](../OWNER_DECISIONS.md), [Paper crosswalk](../PAPER_LOCAL_ACCEPTANCE.md) and [owner review sheet](PAPER_OWNER_REVIEW.md).

## Paper readiness decision request

Ask the owner to record a criterion-by-criterion disposition against the exact current campaign manifest, source identity, reviewer and timestamp. The following local evidence supports assessment.

| Criterion | Evidence and remaining limit |
|---|---|
| Subtype and constraints | PostgreSQL migration, upgrade/rollback and repeat checks in the sanctioned regression. Applies to disposable PostgreSQL. |
| Canonical bytes and fingerprints | PaperCanonicalizerTest and PaperRawInputFingerprintTest cover approved protected vectors and invalid raw inputs. Preserve numerical/profile contracts. |
| Atomicity, isolation and rollback | PaperProjectPersistencePostgresIntegrationTest covers owner-scoped create/save, concurrent saves, subtype and receipt failure rollback. |
| Recovery and replay | The same integration class covers lost commit acknowledgement and exact replay. No general shared recovery implementation follows. |
| Security and HTTP | PaperProjectHttpPostgresIntegrationTest and paper-disposable-api.spec.ts cover disposable authentication, CSRF/Origin, ownership masking, validation, rate limiting and replay. Controller flag test checks both profile and opt-in. |
| Resources | PaperLocalWorkloadTest and local resource evidence cover synthetic bounded cases. OD-07 target capacity and approved production limits remain unresolved. |

The [local crosswalk](../PAPER_LOCAL_ACCEPTANCE.md) names individual tests and qualifications. Request an explicit decision on whether disposable evidence meets each readiness criterion and whether any target evidence is required for the proposed environment. Record **satisfied**, **changes required**, or **insufficient evidence** with rationale for each criterion. A positive readiness disposition still requires a separate bounded activation authorization specifying environment, routes, capabilities, security controls, limits and rollback. No general UI, COPY, templates or export follows automatically. Production remains subject to OR-05, OR-08, clock and release gates.

If activation is separately approved, verify default-off flags, unauthenticated/CSRF/ownership denial, invalid payloads, atomic failure and replay, migration compatibility, resource limits and browser workflows for the exact approved UI. Roll back by disabling the newly authorized route and UI, preserving committed revisions and receipts for reconciliation. Exercise rollback in a disposable environment before exposure. Any schema rollback needs its own reviewed data-preservation plan. Physical suitability remains unverified.

## Historical seventh hash

The [search record](../evidence/blocker-resolution-20261219/paper-history.json) identifies expected SHA-256 `3075b2afc8a33a025a6129580f00b79d461bfebf1d2c153e6825dc5d863f65` for `PaperProjectPersistencePostgresIntegrationTest.java`. The workspace candidate has SHA-256 `3ea286d269388dca487c4ba22e465ebf9cc4f7d93dc600830108db1991cda4bd`. No matching archive member was found within the recorded search scope. Six later source identities support evolution and cannot establish the missing historical bytes.

Request that the evidence custodian supply an authentic retained snapshot and its provenance. Verify the exact bytes against the recorded hash and retain the chain of custody. If unavailable, request a formal owner disposition explicitly acknowledging the gap and its effect on historical claims. Preserve original manifests. Do not reconstruct bytes to claim historical provenance. Reproduce the bounded search with `python -B ops/verification/search-paper-provenance.py`. Its scope excludes .git, node_modules, target, graphify-out, .venv and __pycache__.

## Shared assistance and export decisions

Request a separate decision for template browsing and bounded suggestions. Specify participating studios, immutable template IDs and versions, approved baseline dimensions, profile pins, explicit user confirmation, unsupported/ambiguous behavior, authorization, resource limits and ownership. Existing Paper template identities and profile pins are described in [owner decisions](../OWNER_DECISIONS.md), but baseline dimensions remain unapproved. No implicit defaults or cross-studio conversion are authorized. Keeping assistance absent leaves W1 unassessed.

Keep studio-specific export behavior under the existing approvals. OD-26 covers Brick saved-revision export. Any Book exception or Paper export requires its own approved source, format, content, error and resource contract. Reconsider narrow transport helpers after a second authorized consumer demonstrates shared behavior. Broad export registries and generic shared persistence/recovery require separate decisions.

For an approved shared slice, test exact pinned versions, incompatible inputs, bounded suggestion responses, explicit confirmation, accessibility and failure behavior. Test each studio independently and ensure disabled routes remain inaccessible. Roll back the new opt-in and UI, retaining existing studio contracts and persisted identities. No shared implementation or release authorization is asserted here.

## Scoped owner requests

**Shared assistance.** Decide whether to authorize versioned template browsing and deterministic bounded suggestions for explicitly named studios. Specify approved baseline dimensions and profile pins, the treatment of ambiguous or unsupported inputs, resource limits and explicit user confirmation. A proposed suggestion must not write a project or silently supply missing dimensions. Preserve owner isolation and existing studio canonicalization. Verify unique, ambiguous, unsupported, stale-version and cross-owner cases, keyboard operation and safe failures. Disable the new opt-in and retain existing saved revisions if the slice is withdrawn.

**Shared workflow.** Decide whether to authorize shared revision selection, conflict recovery and permanent deletion for named studio scopes. Specify owner-scoped identity, expected-version checks, immutable revision handling, recovery receipts, retention and confirmed deletion behavior under the existing decisions. Define failure and replay outcomes before implementation. Test concurrent writes, lost acknowledgements, cross-owner denial, expired receipts, confirmation and deletion isolation. Disable newly authorized routes and UI on rollback, preserving existing revision and receipt semantics. Permanent deletion cannot be reversed by a UI rollback and needs an explicitly approved recovery policy.

Record each decision separately with the owner identity, scope, conditions, timestamp, evidence hashes and signed authorization. Existing private Book and Brick workflows do not authorize these shared capabilities. Keep each gate open until its authorized implementation and verification pass.
