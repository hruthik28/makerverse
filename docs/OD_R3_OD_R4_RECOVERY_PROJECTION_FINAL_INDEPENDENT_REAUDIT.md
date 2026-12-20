# OD-R3 / OD-R4 Recovery Projection Final Independent Re-audit

## Executive verdict

**NOT READY FOR OWNER REVIEW.** The Milestone 6.30 changes resolve the earlier MRC-02 and MRC-03 defects and correct FSR-01's use of `state=recent`. However, the current normative contract still has response-projection and lifecycle ambiguities, and the acceptance matrix does not consistently assert the declared public DTO. Those are material contract defects, not implementation-test gaps.

This is a documentation audit. It does not verify implementation behavior, recovery-ledger persistence, transaction fencing, or studio feasibility. OR-08 remains pending and OR-09 remains not authorized; Phase 7 / Milestone 7 remains NOT READY and unauthorized.

## Reviewer independence and scope

The audit was independently reviewed by the fresh `milestone_631_reviewer` subagent, which reports it did not author Milestones 6.26, 6.28, 6.30, or this 6.31 audit. The primary reviewer also inspected the current normative clauses and matrix directly. The audit compared the original audit history, the 6.30 correction report, the 86-row current matrix and its traceability section, API/data/security/product/test/release documents, owner records, and fingerprint preservation baselines. No implementation or feasibility tests were run.

Reviewed current sources include:

- `docs/OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_FINAL_INDEPENDENT_REAUDIT.md`
- `docs/OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md`
- `docs/OD_R3_OD_R4_RECOVERY_PROJECTION_AND_ACCEPTANCE_CORRECTIONS.md`
- `docs/OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_CORRECTIONS.md`
- `docs/API_SPECIFICATION.md`, `docs/DATA_MODEL.md`, `docs/SECURITY_DESIGN.md`
- `docs/UX_FLOWS.md`, `docs/SCREEN_SPECIFICATIONS.md`, `docs/TEST_STRATEGY.md`, `docs/RELEASE_CRITERIA.md`
- `docs/OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md`, `docs/OWNER_DECISIONS.md`, `docs/OWNER_DECISIONS_REQUIRED.md`, `docs/OPEN_QUESTIONS.md`, `docs/PROJECT_STATUS.md`
- `docs/OD_R3_OD_R4_CONTRACT_AUDIT.md`, `docs/OD_R3_OD_R4_REMEDIATION_PLAN.md`, and governing architecture references.

## Summary findings

### F-01 — Declared public recovery DTO is not the case matrix's response vocabulary

`docs/API_SPECIFICATION.md` → **Proposed owner mutation recovery (pending owner approval)** declares one closed response schema, `MutationRecoveryItem`, with common fields and `identity.kind` / `state` discriminators. It does not declare wire response variants named `SaveRecoveryItem`, `CreateRecoveryItem`, or `CopyRecoveryItem`. The matrix nevertheless expects these names in MRC-04–08, MRC-15, MRC-18–19, MRC-24, and numerous FSR cases (see **Acceptance case matrix**). Other cases use shorthand such as `200 COMMITTED` or `200 NOT_COMMITTED` without asserting the complete declared envelope.

These labels may be intended as test aliases, but no normative alias rule says so. Consequently, those cases are not machine-testable against the sole declared DTO without guessing whether the named types are actual wire variants or merely shorthand. API, data model, security, UX and release prose mostly point to the single union, while the matrix uses per-kind names. **Required before owner review:** make cases assert the exact `MutationRecoveryItem` envelope (`identity.kind`, route ID/scope, state, state-specific result and common fields), or explicitly define non-wire test aliases and their exact mapping. Do not create competing wire variants.

### F-02 — Item lookup outcome list omits PREPARED and IN_PROGRESS

The API defines `GET /mutation-recovery/{intentId}` as returning `200 MutationRecoveryItem`, and the union includes all five states. But the following **Reconciliation item lookup outcomes** list names only `COMMITTED`, `NOT_COMMITTED`, `OUTCOME_UNKNOWN`, and `404 OPERATION_NOT_FOUND`. `PREPARED` and `IN_PROGRESS` are omitted. `docs/DATA_MODEL.md` → **Proposed durable mutation recovery record** repeats the same omission. MRC-18 and MRC-20 and FSR-04/15 require item lookup or reservation-follow-up to expose `IN_PROGRESS` or `PREPARED`.

The general `200 MutationRecoveryItem` sentence suggests these states may be returned; the enumerated outcome sentence suggests the opposite. The API and data model therefore leave the observable item endpoint contract internally contradictory. **Required before owner review:** enumerate all five state responses and exact conditions in both normative locations, or make the one authoritative union rule explicit and remove the incomplete outcome list.

### F-03 — NOT_COMMITTED is both terminal and retry-transitionable

API **Proposed owner mutation recovery**, DATA_MODEL **Proposed durable mutation recovery record**, and the 6.30 correction report call `NOT_COMMITTED` terminal, include it in `recent` terminal discovery, and allow it to transition back to `IN_PROGRESS` after separately approved same-ID/body retry. It is not stated whether terminality applies to an individual attempt, an intent projection, or only an interval before a new attempt. The public DTO exposes one intent-level `state`, while the data model separately defines attempts. Thus a client may receive `NOT_COMMITTED` as a final outcome and later see the same intent become active again without an explicit state-history or attempt projection rule.

OR-03 keeps retry policy pending, but the contract still needs a deterministic lifecycle independent of selecting the retry policy. **Required before owner review:** distinguish intent state from attempt terminal state and specify whether a retry is a new attempt under the same intent, how state history/timestamps advance, and how a terminal list item can re-enter `unresolved` without duplication or omission.

### Resolved correction areas

- **MRC-02:** API reservation schema declares route-specific `requestId` for SAVE, `operationId` for CREATE/COPY; a new reservation returns `201`, exact reservation replay returns `200` with the same immutable body and per-delivery correlation changes. Business receipt replay is separately defined. The case now matches that contract. References: API **Proposed owner mutation recovery**; DATA_MODEL **Proposed durable mutation recovery record**; matrix MRC-01/02/20/21/25.
- **MRC-03:** G4 is the missing-intent gate after G1–G3 and applicable owner/project access. The case correctly says G1–G3 pass, no receipt or prepared intent exists, G4 returns `409 MUTATION_INTENT_REQUIRED` without a field pointer, G5–G10 do not run, and no business side effects occur. Reservation creation is a distinct prior operation; it is not asserted as a side effect of this rejected business request. References: API **Studio error precedence and problem types**, G4; matrix MRC-03.
- **FSR-01:** It queries `state=recent`, not `unresolved`, and describes an in-window retained COMMITTED SAVE. It correctly separates discovery from item lookup. References: API **Proposed owner mutation recovery**; matrix FSR-01.

## Recovery states, filters, and public projection

The proposed state meanings are otherwise usefully separated: PREPARED = reservation with no accepted business body; IN_PROGRESS = live controlled worker/transaction; OUTCOME_UNKNOWN = no authoritative live worker and unresolved commit/rollback; COMMITTED = committed result; NOT_COMMITTED = authoritative noncommit. `unresolved` includes the first three regardless of age; `recent` includes those plus retained terminal states at inclusive `createdAt >= E - R_recent`. These meanings appear in API, DATA_MODEL, SECURITY_DESIGN and UX_FLOWS. Owner approval for the recovery ledger, retention, finite horizon, and queue remains outstanding.

The public field inventory is concrete at a high level: common identity/timestamps/count/state; result null for PREPARED/IN_PROGRESS/OUTCOME_UNKNOWN; an outcome-only result for NOT_COMMITTED; and a kind-matched project/revision result for COMMITTED. However, many cases assert only a named shorthand variant or state and do not validate all common fields, ID/scope correspondence, result nullability, terminal result presence, timestamp semantics, or deleted/pruned states. F-01 applies even where the scenario itself is valid.

Pagination has deterministic per-page snapshot and tuple ordering, with live movement between pages and restart guidance. FLT-09 states a state transition can move an item between filters. Its observable recovery relies on refreshing `recent` or a known item locator; it does not grant a stable multi-page snapshot. Owner-controlled cursor and retention policies remain open.

## Individual assessment of all 86 cases

Status is at the documentation level only. **PARTIAL** means the scenario is useful but its response assertion is not fully bound to the declared DTO or a lifecycle rule above. **PASS** means the written scenario is unambiguous against the current contract; it does not mean executed. No case is marked implementation-tested.

| Case | Status | Evidence-based assessment |
|---|---|---|
| ARC-01 | PASS | ArchiveOnly is an explicitly declared response with verification markers; current-head distinction is preserved. |
| ARC-02 | PASS | Stored unsupported schema is separated from decoder loss and has a specific response. |
| ARC-03 | PASS | Expects only the declared HistoricalDecoderUnavailable fields. |
| ARC-04 | PASS | Missing archive fails without rewriting retained metadata. |
| ARC-05 | PASS | Current-head decoder loss cannot fall back to archive success. |
| ARC-06 | PASS | Historical derivation is requested against the selected revision and healthy dependencies. |
| ARC-07 | PASS | Digest mismatch is a non-mutating integrity failure before decoding. |
| ARC-08 | PASS | Invalid profile has no fallback. |
| ARC-09 | PASS | Invalid archive encoding fails before decode and preserves source. |
| ARC-10 | PASS | Typed saved-input-only read explicitly skips derivation and reports NOT_EVALUATED. |
| ARC-11 | PASS | Metadata/provenance mismatch prevents archive success and decoding. |
| CPY-01 | PARTIAL | First-copy path is coherent, but labels a “pre-intent mutation contract” without an explicit activation/version boundary relative to the proposed mandatory reservation flow. |
| CPY-02 | PASS | Archive inspection is non-mutating and has a declared ArchiveOnly response. |
| CPY-03 | PASS | New eligible null configuration rejects at G6 with exact status/pointer and no business side effects. |
| CPY-04 | PARTIAL | The pre-intent mode boundary is not defined; otherwise the typed destination and decoder conditions are clear. |
| CPY-05 | PASS | Complete typed payload and unavailable destination decoder are distinguished at G7 with no committed destination. |
| CPY-06 | PASS | Caller-submitted unsupported version has its exact G7 400 and pointer. |
| CPY-07 | PARTIAL | Error plus follow-up GET are stated, but no full public recovery envelope is asserted; affected by F-01. |
| CPY-08 | PARTIAL | Correctly leaves transport outcome unknown, but the follow-up response is not asserted as the declared full DTO. |
| CPY-09 | PASS | Exact business receipt replay returns the original compact result without a second destination. |
| DR-01 | PASS | Current decoder unavailable produces the distinct current-head failure. |
| DR-02 | PASS | Decoder withdrawn before invocation is distinguished from unsupported stored schema. |
| DR-03 | PASS | Decoder execution failure preserves the head and is not treated as caller schema error. |
| DR-04 | PASS | Missing relation/pin integrity is detected before decode. |
| DR-05 | PASS | Typed/archive disagreement returns integrity failure without normalization. |
| DR-06 | PASS | Intentional historical decoder retirement uses ArchiveOnly. |
| DR-07 | PASS | Current derived read has healthy required stages and no export claim. |
| DR-08 | PASS | Transient archive access outage is distinct from corruption. |
| DR-09 | PARTIAL | The separate item-GET outcome uses abbreviated `200 NOT_COMMITTED`, not the complete declared DTO. |
| DR-10 | PARTIAL | Outcome-unknown item response gives state but not the full DTO required by API. |
| DR-11 | PASS | Unsupported submitted schema is the typed G7 error, not decoder unavailability. |
| DR-12 | PASS | Current stored-schema decoder error preserves bytes/head and has no archive fallback. |
| DR-13 | PASS | Saved-input-only response skips derivation dependency and makes no validation/export claim. |
| MRC-01 | PASS | SAVE reservation request/response fields and PREPARED initial state are explicit. |
| MRC-02 | PASS | Exact immutable replay contains the declared requestId; per-delivery correlation differs. |
| MRC-03 | PASS | G1–G3 then G4 rejection is coherent, exact, and side-effect bounded. |
| MRC-04 | PARTIAL | Uses undeclared `SaveRecoveryItem` alias and does not spell out the complete MutationRecoveryItem fields. |
| MRC-05 | PARTIAL | Same undeclared named variant; item response projection is not fully asserted. |
| MRC-06 | PARTIAL | State/result shorthand omits the complete public identity and common envelope. |
| MRC-07 | PARTIAL | State/result shorthand omits the complete public identity and common envelope. |
| MRC-08 | PARTIAL | Uses undeclared `SaveRecoveryItem` alias for list projection. |
| MRC-09 | PARTIAL | State membership/order are testable, but response projections are not asserted against the declared item union. |
| MRC-10 | PASS | Uniform 404 is explicitly not evidence of noncommit. |
| MRC-11 | PASS | Foreign item lookup is uniformly masked with no owner metadata disclosure. |
| MRC-12 | PASS | Changed SAVE deadline has a specific key-reuse conflict and no new attempt. |
| MRC-13 | PASS | COPY source change reusing the logical key is a deterministic conflict after owner checks. |
| MRC-14 | PASS | Live-receipt digest mismatch precedes typed validation and prevents a duplicate revision. |
| MRC-15 | PARTIAL | Uses undeclared `CreateRecoveryItem` list projection. |
| MRC-16 | PASS | Recovery-store outage is 503 and does not assert terminal state. |
| MRC-17 | PASS | Late body after trusted deadline closure is rejected; NOT_COMMITTED requires admission fencing. |
| MRC-18 | PARTIAL | Requires item lookup to return IN_PROGRESS, omitted from the API and data-model enumerated item-lookup outcomes; full DTO fields are also not asserted. |
| MRC-19 | PARTIAL | Correct state distinction, but shorthand DTO does not bind to complete declared public fields. |
| MRC-20 | PARTIAL | Follow-up IN_PROGRESS item lookup is omitted from the enumerated item-lookup outcome list; reservation replay itself is coherent, but the full DTO is not asserted. |
| MRC-21 | PASS | Unique reservation serialization gives exactly one 201 and one 200 immutable reservation. |
| MRC-22 | PASS | Changed CREATE deadline returns a specific conflict without creating another intent. |
| MRC-23 | PASS | Legacy exact receipt replay precedence is explicitly stated as a compatibility case. |
| MRC-24 | PARTIAL | Uses undeclared `SaveRecoveryItem` alias and incomplete result projection. |
| MRC-25 | PASS | Lost reservation acknowledgment retries same logical key and exact reservation body. |
| MRC-26 | PASS | COPY deadline mismatch conflicts under same operation ID. |
| FSR-01 | PARTIAL | Correctly uses `recent`, but expects undeclared `SaveRecoveryItem` and abbreviated projection. |
| FSR-02 | PARTIAL | `200 NOT_COMMITTED` is not bound to full DTO envelope and state-field assertions. |
| FSR-03 | PARTIAL | Correct OUTCOME_UNKNOWN distinction, but named alias/abbreviated item does not assert full DTO. |
| FSR-04 | PARTIAL | The unresolved collection contract includes PREPARED, but the case uses an undeclared kind-specific variant rather than the full `MutationRecoveryItem` schema. |
| FSR-05 | PARTIAL | COMMITTED result after receipt expiry is plausible, but the response projection is shorthand rather than the full DTO. |
| FSR-06 | PASS | Missing retained evidence is 404/unknown, not noncommit, with no retry. |
| FSR-07 | PARTIAL | Cursor/order are specified, but exact item DTO shape and fields per returned row are not asserted. |
| FSR-08 | PARTIAL | Correct deletion projection intent, but `CreateRecoveryItem` is not a declared wire variant and full common fields are omitted. |
| FSR-09 | PASS | Owner switch and foreign locator behavior are explicit and non-disclosing. |
| FSR-10 | PARTIAL | NOT_COMMITTED projection is abbreviated; result evidence and common fields are not fully asserted. |
| FSR-11 | PASS | Store outage returns 503; client remains unknown and performs no mutation retry. |
| FSR-12 | PARTIAL | Project/revision state fields are named, but the full typed COMMITTED DTO is not asserted. |
| FSR-13 | PARTIAL | Fresh-session route is correct, but uses undeclared `CreateRecoveryItem` shorthand. |
| FSR-14 | PARTIAL | Fresh-session route is correct, but uses undeclared `CopyRecoveryItem` shorthand. |
| FSR-15 | PARTIAL | The unresolved collection contract includes IN_PROGRESS, but the case uses an undeclared kind-specific variant rather than the full `MutationRecoveryItem` schema. |
| FSR-16 | PARTIAL | Filter omission is coherent, but “Show general recovery limitation” has no exact UI evidence/copy and does not fully assert the response DTO. |
| FSR-17 | PARTIAL | Correct deleted COPY result intent, but kind-specific alias and full DTO fields are undeclared/unasserted. |
| FSR-18 | PARTIAL | Correct in-window terminal discovery, but named alias and abbreviated result projection do not prove exact public schema. |
| FLT-01 | PARTIAL | Boundary inclusion is explicit, but record's complete terminal DTO and result projection are not asserted. |
| FLT-02 | PARTIAL | Boundary exclusion is explicit, but response DTO/membership fields are abbreviated. |
| FLT-03 | PARTIAL | Boundary inclusion is explicit, but response DTO/membership fields are abbreviated. |
| FLT-04 | PASS | Recent query fails closed with 503 on untrusted DB time; no partial list or state effect. |
| FLT-05 | PARTIAL | Unresolved state-only read is coherent, but returned item is not checked against the full declared DTO. |
| FLT-06 | PASS | Invalid timestamp fails whole page and preserves record/diagnostics. |
| FLT-07 | PARTIAL | Deterministic cursor traversal is clear, but exact projected rows are not fully asserted. |
| FLT-08 | PASS | Cross-owner cursor fails before disclosing records with a precise pointer. |
| FLT-09 | PARTIAL | Filter transition is described, but `may omit` is not a single exact page result and relies on a future fresh query; it needs a fixed interleaving oracle to be fully deterministic. |

The 86 IDs are unique in the current detailed matrix: ARC 11, CPY 9, DR 13, MRC 26, FSR 18, FLT 9. The per-case statuses above identify the response-shape and lifecycle gaps rather than treating ID presence as completion.

## Traceability of the 41 original Milestone 6.26 scenarios

The matrix contains a mapping row for every original identifier, and all cited replacement IDs exist in the 86-ID registry. Coverage is traceable at the scenario-family level. The mapping does not cure the DTO/lifecycle defects above. Status below assesses whether the original intent remains represented in the listed replacements.

| Original | Replacement IDs | Audit status and reason |
|---|---|---|
| ARC-01 | ARC-01 | PASS — retained non-head ArchiveOnly case. |
| ARC-02 | ARC-02 | PASS — unsupported historical schema. |
| ARC-03 | ARC-03 | PASS — historical decoder-unavailable shape. |
| ARC-04 | ARC-04, ARC-07, ARC-08, ARC-09, ARC-11 | PASS — missing, digest, profile, encoding, and metadata branches separated. |
| ARC-05 | ARC-05 | PASS — current-head decoder requirement. |
| ARC-06 | ARC-06, ARC-10 | PASS — derivation requested versus skipped. |
| CPY-01 | CPY-01, CPY-09 | PARTIAL — pre-intent versus proposed-intent activation boundary is unspecified. |
| CPY-02 | CPY-02 | PASS — archive inspect only. |
| CPY-03 | CPY-03 | PASS — null-root G6 rejection. |
| CPY-04 | CPY-04 | PARTIAL — pre-intent mode boundary is unspecified. |
| CPY-05 | CPY-05 | PASS — destination decoder unavailable. |
| CPY-06 | CPY-06 | PASS — unsupported submitted schema. |
| CPY-07 | CPY-07, CPY-08 | PASS — confirmed rollback and uncertain outcome separated. |
| DR-01 | DR-01 | PASS — current decoder absent. |
| DR-02 | DR-02, DR-09, DR-10 | PASS — read withdrawal, proven rollback, and uncertain commit represented. |
| DR-03 | DR-03, CPY-06, DR-06, DR-11, DR-12 | PASS — decoder execution, submitted schema, retirement, and current stored-schema cases represented. |
| DR-04 | DR-04 | PASS — missing relation/pin evidence. |
| DR-05 | DR-05 | PASS — archive/readback mismatch. |
| DR-06 | DR-06, DR-01 | PASS — historical retirement versus current decoder requirement. |
| DR-07 | DR-07, ARC-06, ARC-10, DR-13 | PASS — requested derivation and saved-input-only paths. |
| DR-08 | DR-08 | PASS — transient archive dependency. |
| MRC-01 | MRC-01, MRC-21 | PASS — typed reservation and concurrent exact reservation. |
| MRC-02 | MRC-02, MRC-12, MRC-13, MRC-14, MRC-20, MRC-22, MRC-26 | PASS — exact replay and key/deadline/scope conflicts; MRC-20 still has the separate lookup omission. |
| MRC-03 | MRC-03 | PASS — missing intent at G4. |
| MRC-04 | MRC-04 | PARTIAL — COMMITTED projection named but not asserted as full DTO. |
| MRC-05 | MRC-05, MRC-24 | PARTIAL — receipt expiry covered, projection incomplete. |
| MRC-06 | MRC-06 | PARTIAL — authoritative noncommit state is present, full DTO omitted. |
| MRC-07 | MRC-07, MRC-19 | PARTIAL — unresolved outcome covered, full DTO omitted. |
| MRC-08 | MRC-08, MRC-15, MRC-25 | PARTIAL — fresh reservation discovery uses undeclared per-kind item names. |
| MRC-09 | MRC-09, FLT-07, FLT-08, FLT-09 | PARTIAL — ordering/cursor scenarios exist; item projections and transition oracle need exactness. |
| MRC-10 | MRC-10, MRC-16 | PASS — expired record and unavailable store distinguished. |
| MRC-11 | MRC-11, FSR-09 | PASS — owner masking and account switch. |
| FSR-01 | FSR-01, FSR-13, FSR-14 | PARTIAL — correct recent filter, incomplete DTO response assertions. |
| FSR-02 | FSR-02, FSR-10, FSR-18 | PARTIAL — noncommit retained/discovered, but abbreviated DTO. |
| FSR-03 | FSR-03, FSR-15, MRC-18, MRC-19 | PARTIAL — processing and unknown split, but item-outcome omission and DTO issue remain. |
| FSR-04 | FSR-04 | PARTIAL — PREPARED is allowed in the unresolved collection, but the per-kind response alias is not declared and the complete DTO is not asserted. |
| FSR-05 | FSR-05, FSR-10 | PARTIAL — terminal receipt-expiry recovery uses incomplete response projection. |
| FSR-06 | FSR-06, FSR-11 | PASS — missing evidence vs service outage distinct. |
| FSR-07 | FSR-07, FLT-07, FLT-08, FLT-09 | PARTIAL — pagination cases exist but complete row DTO and live-transition oracle are incomplete. |
| FSR-08 | FSR-08, FSR-17 | PARTIAL — deleted destination variants exist but named aliases/full public shapes are not defined. |
| FSR-09 | FSR-09, MRC-11 | PASS — account/owner isolation. |

## Earlier audit findings and regression check

The original 15 finding IDs are H1–H7, M1–M5, and L1–L3. Current documents preserve most prior design direction, but documentation readiness does not close owner, feasibility or implementation gates.

| Original finding | Current assessment | Evidence and remaining dependency |
|---|---|---|
| H1 — Receipt expiry and uniqueness | PARTIAL, no new regression found | DATA_MODEL **Receipt reservation and expiry**, API **G4**, clock/recovery contracts specify uniqueness, fixed deadline and fencing. OR-03 and implementation race/recovery tests remain. NOT_COMMITTED retry lifecycle ambiguity remains adjacent. |
| H2 — Copy recovery after source deletion | PARTIAL, no new regression found | API **Copy reconciliation**, proposed recovery DTO and FSR-14/17 retain owner-scoped result metadata. OR-01/03 retention choices and runtime evidence remain. |
| H3 — Version/resource transitions | PARTIAL, no new regression found | API **Version and resource transitions**, DATA_MODEL destination/pin rules. OR-02/OR-07 feasibility tuples and implementation evidence remain. |
| H4 — Historical reads and concurrent mutation | PARTIAL, no new regression found | API historical read, DATA_MODEL snapshot/transaction rules and decoder cases preserve read semantics. Runtime concurrency/retention evidence remains. |
| H5 — Legacy migration and recovery | PARTIAL, no new regression found | DATA_MODEL **Migration and compatibility** retains preflight/fencing. No migration execution evidence in this audit. |
| H6 — Raw bytes, validation and fingerprint coverage | PARTIAL, no new regression found | Fingerprint docs/fixtures remain unchanged by this audit; canonicalizer and rejection behavior are not implemented or tested. |
| H7 — Bounded admission and studio enablement | BLOCKED BY FEASIBILITY | API admission rules exist; Paper, Book, Brick and shared workload evidence remain separate gates. |
| M1 — Wire shapes and aliases | PARTIAL / current response-alias defect | API declares one `MutationRecoveryItem`; matrix names kind-specific response types without declaring aliases. |
| M2 — Problem and success precedence | PARTIAL, no new regression found | API **Studio error precedence and problem types** gives ordered gates; MRC-03 aligns. Implementation must verify behavior. |
| M3 — Column/constraint overlap | PARTIAL, current state lifecycle ambiguity | DATA_MODEL proposed states distinguish attempts, but intent terminality/retry transition remains unclear. Physical schema is not approved. |
| M4 — Numeric lexical closure | PARTIAL, no regression established here | Existing API/fingerprint rules remain; production canonicalizer and studio acceptance remain unverified. |
| M5 — Pagination and caching | PARTIAL, no new regression found | API filter/cursor semantics and FSR/FLT coverage exist; DTO row assertions and pending cursor owner choices remain. |
| L1 — Trace identity | RESOLVED AT DOCUMENTATION LEVEL | API **Request and error conventions** and Security **Recovery** distinguish route mutation ID, intentId, and per-delivery correlation; MRC-02 tests changed correlation. |
| L2 — Exact expiry intervals | PARTIAL, no new regression found | DATA_MODEL receipt and watermark rules preserve boundaries; OR-03/OR-05 policy selections and runtime clock tests remain. |
| L3 — Planning/schema authority | RESOLVED AT DOCUMENTATION LEVEL | API is normative; correction report and project tracking classify proposals and unexecuted cases. Detailed owner approval remains pending. |

## Cross-document consistency and MRC-02 / MRC-03 / FSR-01

- Canonical copy route remains `POST /projects/{projectId}/copies`; the path is the authorized source, destination is a distinct server-created project, and the response identifies the destination. API, DATA_MODEL, SECURITY_DESIGN, UX_FLOWS, SCREEN_SPECIFICATIONS, TEST_STRATEGY and RELEASE_CRITERIA agree. No active singular `/copy` route was found in the inspected current contracts.
- `HistoricalDecoderUnavailable` does not expect undeclared `archiveVerification` or `metadataVerification` fields in ARC-03. ArchiveOnly checks remain processing guarantees/declared markers and do not establish semantic validity. Current-head reopen remains separately decoder-required.
- API G6 correctly rejects eligible `configuration:null` at `/configuration`; complete typed payload with unavailable destination decoder is distinct G7 `503 CURRENT_DECODER_UNAVAILABLE`. MRC-03 is an unrelated G4 missing-intent case and is coherent.
- MRC-02 is coherent on stable SAVE `requestId`, immutable reservation replay and per-delivery correlation. Reservation replay does not imply business commit.
- FSR-01 correctly queries `recent`; it does not query `unresolved` for COMMITTED.
- API **Reconciliation item lookup outcomes** and DATA_MODEL **Proposed durable mutation recovery record** both omit PREPARED and IN_PROGRESS from their enumerated item-lookup results despite the union and matrix cases. This shared omission is not corrected by the UX/security prose.
- API/data/model/correction report call NOT_COMMITTED terminal while allowing transition to IN_PROGRESS after approval. The intent DTO has no attempt number/history field to explain the transition.
- `PROJECT_STATUS.md` says all states and projections are synchronized and all 86 cases are specified. That is an overstated documentation-completion claim until the above wire and lifecycle conflicts are fixed; it does not amount to runtime evidence.

## Owner decisions and authorization

The current `docs/OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md` and `docs/OWNER_DECISIONS_REQUIRED.md` records show:

| Decision | Verified state |
|---|---|
| OR-01 | Pending |
| OR-02 | Pending |
| OR-03 | Pending |
| OR-04 | Pending |
| OR-05 | Pending |
| OR-06 | Conditional |
| OR-07 | Pending evidence |
| OR-08 | Pending |
| OR-09 | Not authorized |

The recovery ledger/API, evidence retention, retry policy, `R_recent`, cursor policy and fresh-session queue remain proposals and owner-controlled. No approval is inferred from Milestone 6.30. OR-08 cannot be treated as satisfied by this audit, and OR-09 remains not authorized.

## Fixture and prior-case integrity

Read-only `Get-FileHash -Algorithm SHA256` checks returned the recorded values:

| File | SHA-256 | Result |
|---|---|---|
| `docs/OD_R3_OD_R4_CLOCK_READ_RECOVERY_FINAL_CORRECTIONS.md` (31 Milestone 6.24 cases) | `04BDF79C6AF9B46E650BA61B7B7945239CED7C6A6512A8541B7CDCCB515FF6A9` | Matches recorded baseline. |
| `docs/CONFIGURATION_FINGERPRINT_VECTORS.json` | `52BE1DABAF3D168384017341C74AB2E137AC34F8286E70788623B98E0E4B7565` | Matches recorded baseline. |
| `docs/CONFIGURATION_FINGERPRINT_INPUT_VECTORS.json` | `27BCB85FA5EE4678E92951DF44B3E74BE150DECEA47DA502CCE18EAEB1997775` | Matches recorded baseline. |

The fixture files retain 38 positive expectations and 17 rejection mappings. Byte identity proves preservation only; it does not prove a production canonicalizer or rejection implementation. The 31 prior cases are unchanged by their baseline hash. The 86 current cases and 41 mappings were read as documentation; none was executed.

## Evidence boundary and next step

No application, database, browser, Playwright, implementation, replication, or feasibility test was run. No production canonicalizer, recovery ledger, recovery API, decoder, or fresh-session queue is verified by this review. The only file created by this audit is this report. No source contract or fixture was edited. The Git index remains empty; there is no commit and no remote. No Git mutation was performed.

**Required next step:** correct the single public item lookup outcome contract to cover all five states; resolve intent-versus-attempt terminality for NOT_COMMITTED retries; and revise the case matrix so every recovery response asserts the declared `MutationRecoveryItem` discriminated union and exact field projection, with a fixed pagination-transition oracle. Then obtain another fresh independent documentation re-audit. Owner decisions and all independent feasibility, user validation, visual-reference, workload, implementation-test and release gates remain separate. Do not begin OR-08 or Phase 7.
