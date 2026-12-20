# OD-R3 / OD-R4 Recovery DTO, Lookup-State, and Lifecycle Corrections

## Status and boundary

This documentation-only correction responds to the three material findings in [Milestone 6.31 independent re-audit](OD_R3_OD_R4_RECOVERY_PROJECTION_FINAL_INDEPENDENT_REAUDIT.md). That historical report, its 86 case assessments, and its 41-scenario traceability table remain unchanged. This correction does not approve the recovery ledger/API, retry policy, retention, visibility, or cursor policy; it does not implement behavior or authorize OR-08 / Phase 7. The next step is a fresh independent documentation re-audit by a reviewer who did not author Milestones 6.26, 6.28, 6.30, or 6.32.

## Finding 1 — Canonical public recovery DTO

**Finding:** Milestone 6.31 found that the matrix named `SaveRecoveryItem`, `CreateRecoveryItem`, and `CopyRecoveryItem` without a declared canonical union and omitted required envelope fields.

**Correction:** API Specification, under **Proposed owner mutation recovery (pending owner approval)**, is the single schema authority. It declares `MutationRecoveryItem = SaveRecoveryItem | CreateRecoveryItem | CopyRecoveryItem`; the discriminator is `identity.kind` with exactly `SAVE`, `CREATE`, or `COPY`, and `state` selects the state/result rules. Each member has the exact required common envelope `{intentId,identity,createdAt,notAfter,stateChangedAt,attemptCount,latestAttempt,state,result}`. `latestAttempt` is explicitly nullable; all other common fields are required and non-null. Each identity has only its route-appropriate stable logical identifier and scope. Per-kind committed results are the API-declared SaveResult/CreateResult/CopyResult; noncommitted, unresolved, prepared and active variants have the exact state-dependent nullability in the API table. Unlisted fields are absent. Delivery correlation IDs, request bodies, receipts, attempt hashes, owner database keys and private storage details are never exposed.

No field is optional. `latestAttempt` and `result` are required keys and use explicit JSON `null` only where the API state table requires it. Fields not declared for the selected union member/state are absent.

The one existing matrix in `OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md` is the case oracle. Its global assertion now requires the complete canonical union schema for every item/list response, including exact field set, kind discriminator, common fields, state-appropriate `latestAttempt` and `result`, fixture-bound timestamps, identity/scope, and no extra fields. Existing named variant references now mean declared union members, not undeclared standalone DTOs. The API remains a proposal pending owner approval.

## Finding 2 — Complete owner-scoped item lookup

`GET /mutation-recovery/{intentId}` returns `200` with the exact kind-matched `MutationRecoveryItem` for every retained state: `PREPARED`, `IN_PROGRESS`, `OUTCOME_UNKNOWN`, conditionally `RETRYABLE`, `COMMITTED`, and `CLOSED_NOT_COMMITTED`. This includes the five states called out by the audit and the terminal/retry states needed by the separated lifecycle.

The response is `404 OPERATION_NOT_FOUND` uniformly for absent, foreign-owner, or no-longer-retained records; the result does not reveal which condition applied and is never proof of noncommit. Receipt expiry alone does not expire a recovery record. A retained record with contradictory/corrupt evidence returns `500 INTERNAL_ERROR`, is preserved, and keeps any required fence in force. Recovery-store/time service unavailability returns generic `503 SERVICE_UNAVAILABLE` where trusted time is required; no application-clock substitution occurs. The caller must be authenticated and the owner predicate is applied before result projection. No foreign project or record metadata is disclosed.

For every item state, the `latestAttempt`, `attemptCount`, `stateChangedAt`, and `result` are populated exactly by the API state table. `PREPARED` has zero attempts and null latest attempt/result. `IN_PROGRESS` has an active latest attempt and null result. `OUTCOME_UNKNOWN` has a fenced unresolved latest attempt and null result. `RETRYABLE` (only after OR-03 approval) and `CLOSED_NOT_COMMITTED` carry a latest immutable `NOT_COMMITTED` attempt and `{outcome:"NOT_COMMITTED"}`; a prepared-only deadline closure has null latest attempt and count zero. `COMMITTED` has a committed latest attempt and full kind-matched result.

## Finding 3 — Logical intent and execution attempt lifecycles

The API and Data Model now define two distinct entities and state machines. `NOT_COMMITTED` is an **attempt** outcome only; it is immutable evidence about that attempt, not a terminal intent state. With OR-03 retry policy unapproved, authoritative noncommit closes the intent as `CLOSED_NOT_COMMITTED`. `RETRYABLE` is a proposed nonterminal intent state available only after explicit OR-03 approval; this document does not grant it.

### Intent transitions

| From | To | Required evidence / condition |
|---|---|---|
| `PREPARED` | `IN_PROGRESS` | G4 admits attempt 1 for exact owner, kind, scope, logical ID, digest and unexpired immutable deadline. |
| `PREPARED` | `CLOSED_NOT_COMMITTED` | Trusted non-regressing E closes the deadline and admission fencing proves no body was or can be accepted. |
| `IN_PROGRESS` | `OUTCOME_UNKNOWN` | Acknowledgment/commit outcome is ambiguous and no live worker can settle it; writes/delivery remain fenced. |
| `IN_PROGRESS` | `COMMITTED` | Authoritative atomic commit evidence. |
| `IN_PROGRESS` | `CLOSED_NOT_COMMITTED` | Rollback is authoritatively confirmed and all possible writers/deliveries are fenced; default while OR-03 is pending. |
| `IN_PROGRESS` | `RETRYABLE` | Same proof of noncommit plus separately approved OR-03 retry policy and still-eligible original deadline. |
| `OUTCOME_UNKNOWN` | `COMMITTED` | Reconciliation proves original commit. |
| `OUTCOME_UNKNOWN` | `CLOSED_NOT_COMMITTED` | Reconciliation proves no commit and fences every possible writer; default while OR-03 is pending. |
| `OUTCOME_UNKNOWN` | `RETRYABLE` | Reconciliation proves no commit, all writers are fenced, and separately approved OR-03 policy permits the same-identity retry. |
| `RETRYABLE` | `IN_PROGRESS` | Exactly one serialized retry admission creates the next attempt with unchanged logical identity, scope, body digest and deadline under approved OR-03 policy. |
| `COMMITTED`, `CLOSED_NOT_COMMITTED` | none | Terminal and immutable. |

Forbidden transitions include direct `OUTCOME_UNKNOWN -> IN_PROGRESS`, any transition out of `COMMITTED` or `CLOSED_NOT_COMMITTED`, retry with a new logical identity, retry while an attempt remains unknown, and treating missing/expired receipt, head comparison, timeout, or test-harness knowledge as proof of noncommit. A committed intent is never retried.

### Attempt transitions

Each accepted attempt has a monotonically increasing `attemptNumber` within its intent and immutable start/transition evidence. Attempts transition `IN_PROGRESS -> OUTCOME_UNKNOWN | NOT_COMMITTED | COMMITTED`; reconciliation may transition an `OUTCOME_UNKNOWN` attempt only to `NOT_COMMITTED` or `COMMITTED`. `NOT_COMMITTED` and `COMMITTED` are terminal immutable attempt records. At most one attempt is active per intent. Exact duplicate delivery resolving to an already accepted attempt does not increment attempt count; an eligible retry is a distinct attempt under the same intent. Per-delivery request/trace correlation changes independently.

### API retry and replay behavior

G4 preserves live receipt precedence. Exact live business receipt replay returns the operation's original declared stored response and has no new attempt or side effect. Without a replayable live receipt: PREPARED can admit attempt 1; IN_PROGRESS returns `409 MUTATION_IN_PROGRESS`; OUTCOME_UNKNOWN returns `409 MUTATION_OUTCOME_UNRESOLVED`; COMMITTED or CLOSED_NOT_COMMITTED returns `409 MUTATION_INTENT_CLOSED`; RETRYABLE can admit the next attempt only after OR-03 approval. These 409s do not disclose mutation result; an owner fetches the item endpoint. Reservation replay remains distinct and returns the same immutable `MutationIntentReservation` body (`201` initial, `200` exact replay). `operationId` remains CREATE/COPY identity; `requestId` remains SAVE identity; `intentId` locates the record; per-delivery `X-Request-Id` equals that delivery's `traceId` and is not reused.

## Acceptance matrix disposition

The 86 Milestone 6.30 case IDs and their scenarios are retained. Five additive, uniquely named cases extend lifecycle coverage without changing the original mapping:

| Case | Coverage | Expected lifecycle evidence |
|---|---|---|
| MRC-27 | Retry after a proven noncommit under a test-only hypothetical OR-03-approved fixture. | Attempt 1 remains NOT_COMMITTED; same-intent attempt 2 becomes IN_PROGRESS; full DTO shows count 2. This is not owner approval. |
| MRC-28 | Two concurrent deliveries race for the same eligible retry. | One attempt 2; competing delivery receives 409 MUTATION_IN_PROGRESS; no duplicate attempt or business side effect. |
| MRC-29 | Exact SAVE replay while the business receipt remains live. | `200 {projectId,savedVersion,revisionId,replayed:true,receiptExpiresAt}` per API; item remains COMMITTED; no new attempt/revision. |
| MRC-30 | Unknown SAVE outcome with missing/expired receipt. | Item GET only returns full OUTCOME_UNKNOWN DTO; client sends no mutation request and retains original identity. |
| MRC-31 | Committed SAVE with expired receipt and retained recovery record. | Mutation request returns `409 MUTATION_INTENT_CLOSED`; item GET returns full COMMITTED item; no new attempt/revision. |

The current matrix therefore contains 91 unique cases: the 86 existing cases plus MRC-27–MRC-31. The 41 original Milestone 6.26 scenarios retain their mapping rows; MRC-27–MRC-31 extend original retry/replay/recovery scenarios and do not replace or remove any. The prior Milestone 6.31 PASS/PARTIAL/FAIL evaluations remain historical and unchanged. All 91 cases are specified, not executed. API item projection and state transition assertions are required for every affected item/list case, with the shared complete-schema oracle applying across the matrix.

Direct recovery-item/list projection cases to which the complete-schema rule applies are: CPY-03, CPY-05–CPY-08, DR-09–DR-11, MRC-04–MRC-09, MRC-15, MRC-17–MRC-20, MRC-24, MRC-27–MRC-31, FSR-01–FSR-05, FSR-07–FSR-08, FSR-10, FSR-12–FSR-15, FSR-17–FSR-18, FLT-01, FLT-03, FLT-05, FLT-07, and FLT-09. Lookup/non-disclosure/failure cases additionally governed by the completed endpoint contract are MRC-10–MRC-11, MRC-16, FSR-06, FSR-09, and FSR-11. Cases asserting reservation replay or business receipt replay remain separate from recovery-item DTO assertions.

## Cross-document synchronization

| Contract | Authoritative update |
|---|---|
| Public DTO, item lookup, intent/attempt states, G4 status codes | `docs/API_SPECIFICATION.md`, **Proposed owner mutation recovery (pending owner approval)** and **Studio error precedence and problem types**. |
| Durable distinct intent/attempt evidence, transition and retention behavior | `docs/DATA_MODEL.md`, **Proposed durable mutation recovery record (owner approval pending)**. |
| Owner-scoped access, masking, retry caution | `docs/SECURITY_DESIGN.md`, **Recovery**. |
| User-facing Processing/Outcome unknown/terminal/retry states | `docs/UX_FLOWS.md`, **Save validation and concurrency recovery**. |
| UI presentation and available actions | `docs/SCREEN_SPECIFICATIONS.md`, recovery queue and duplicate-action states. |
| Case oracle and traceability | `docs/OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md`, the existing acceptance matrix and its original 41-row mapping. No duplicate matrix was created. |
| Implementation gates | `docs/TEST_STRATEGY.md` and `docs/RELEASE_CRITERIA.md`; contract tests remain unexecuted and owner/feasibility/release gates remain separate. |
| Owner/status record | `docs/OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md`, `docs/OWNER_DECISIONS_REQUIRED.md`, `docs/OPEN_QUESTIONS.md`, and `docs/PROJECT_STATUS.md`. |

The earlier [projection correction record](OD_R3_OD_R4_RECOVERY_PROJECTION_AND_ACCEPTANCE_CORRECTIONS.md) retains Milestone 6.30 history and now points to the superseding state contract. The Milestone 6.31 audit is not rewritten.

## Regression and owner-decision checks

- **MRC-02** remains immutable reservation replay: `201` first reservation, exact `200` body replay including stable `requestId`; correlation differs per delivery; no mutation state in reservation.
- **MRC-03** remains G1–G3 pass, G4 rejects missing prepared intent with `409 MUTATION_INTENT_REQUIRED`, no pointer, and no G5–G10 or business side effects.
- **FSR-01** remains committed SAVE discovery through `state=recent`, not `unresolved`; response must validate complete `SaveRecoveryItem`.
- Copy route and G6/G7 behavior are unchanged; archive-only/current-head decoder rules, receipt uniqueness/expiry, watermark, owner isolation, resource retention, migration fencing and validation precedence are not weakened.
- OR-01 Pending; OR-02 Pending; OR-03 Pending; OR-04 Pending; OR-05 Pending; OR-06 Conditional; OR-07 Pending evidence; OR-08 Pending; OR-09 Not authorized. No recommendation or test fixture changes these states.

## Evidence and limitations

No application, database, browser, Playwright, canonicalizer, rejection, or feasibility tests were run. The proposed recovery API/ledger and lifecycle remain unimplemented. The 31 Milestone 6.24 cases, 86 original case IDs, 41 original mapping rows, 38 positive fingerprint vectors, 17 rejection mappings and both fingerprint fixture files were not intentionally changed. Their current hashes must be compared with recorded baselines during completion verification; fixture integrity does not prove implementation behavior.

Phase 7 / Milestone 7 remains **NOT READY** and unauthorized. OR-08 must not start. The next milestone is a fresh independent documentation re-audit by a reviewer who did not author Milestones 6.26, 6.28, 6.30, or 6.32.
