# OD-R3 / OD-R4 Recovery Projection and Acceptance Corrections

## Status and boundary

This documentation-only correction responds to the complete Milestone 6.29 report in [the prior independent re-audit](OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_FINAL_INDEPENDENT_REAUDIT.md). It does not alter that report or its **NOT READY FOR OWNER REVIEW** verdict. It does not approve OR-01–OR-09, implement the proposed intent ledger/API/queue, run tests, begin feasibility work, or authorize OR-08 or Phase 7. Detailed owner approval and production implementation remain separate gates.

**Superseded for current recovery-state semantics:** the historical case-by-case record below treated `NOT_COMMITTED` as an intent state. Current normative definitions are in [API Specification](API_SPECIFICATION.md#proposed-owner-mutation-recovery-pending-owner-approval), [Data Model](DATA_MODEL.md#proposed-durable-mutation-recovery-record-owner-approval-pending), and [Milestone 6.32 corrections](OD_R3_OD_R4_RECOVERY_DTO_LOOKUP_LIFECYCLE_CORRECTIONS.md). Attempt `NOT_COMMITTED` is not an intent state; absent approved retry policy, the terminal intent state is `CLOSED_NOT_COMMITTED`.

The authoritative recovery DTO and filter language is in [API Specification — Proposed owner mutation recovery](API_SPECIFICATION.md#proposed-owner-mutation-recovery-pending-owner-approval). The complete case matrix and 41-row traceability map are in [Targeted Corrections — Acceptance case matrix](OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md#acceptance-case-matrix) and its following traceability section. All acceptance cases are specified and unexecuted.

## Milestone 6.29 remediation checklist

| Audit finding | Correction made | Normative/reference locations | Acceptance coverage |
|---|---|---|---|
| MRC-02: reservation replay expected undeclared `requestId` | Declared route-typed `MutationIntentReservation` response echoes `requestId` for SAVE and `operationId` for CREATE/COPY. Exact reservation replay has the same immutable body as creation; per-delivery correlation changes. Business receipt replay remains a separate compact mutation result. | API §§ Proposed owner mutation recovery, Request and error conventions, G4; Data Model § Proposed owner mutation recovery; Security § Recovery; UX § Save validation and concurrency recovery. | MRC-01, MRC-02, MRC-20, MRC-21, MRC-25; business replay CPY-09 and MRC-23. |
| MRC-03: gates pass through G5 but G4 was expected to reject | Fixed setup uses G1–G3 pass, valid route ID/open deadline, access pass, no live receipt and no PREPARED intent. G4 returns `409 MUTATION_INTENT_REQUIRED`; G5–G10 do not execute. | API § Studio error precedence and problem types, G4; matrix MRC-03. | MRC-03. |
| In-flight recovery projection conflict | Normative states are distinct: PREPARED=no business body accepted; IN_PROGRESS=active controlled worker/transaction; OUTCOME_UNKNOWN=no authoritative live worker and unresolved outcome; COMMITTED and NOT_COMMITTED are terminal. | API § Proposed owner mutation recovery; Data Model § Proposed owner mutation recovery; Security § Recovery; UX § Save validation and concurrency recovery. | MRC-18, MRC-19, MRC-20, FSR-03, FSR-04, FSR-15, FLT-09. |
| Recovery DTO and result projections underspecified | Added a closed, machine-testable `MutationRecoveryItem` union with a kind-specific identity/scope and state-specific `result` rule. Committed results require project/revision references with explicit ACTIVE/DELETED and AVAILABLE/PRUNED/DELETED states; other states have the exact result shape specified in API. Public DTO excludes internal receipt/attempt data. | API § Proposed owner mutation recovery; dependent references in Data Model, Security, UX, Screen Specifications and correction matrix. | MRC-04–08, MRC-10–11, MRC-18–20, FSR-01–18. |
| CPY-07: mandatory client proof was optional in API | A G4-admitted response carries `mutationOutcome:"NOT_COMMITTED"` only when authoritative proof establishes noncommit; otherwise it is `OUTCOME_UNKNOWN`. The test distinguishes immediate response from subsequent item GET. | API § Problem details and mutation outcome; matrix CPY-07/08. | CPY-07, CPY-08, DR-09, DR-10. |
| FSR-01: terminal SAVE expected in `unresolved` | Query is explicitly `state=recent`, with a retained COMMITTED SAVE record whose immutable reservation time is within the approved/proposed inclusive horizon. | API § Proposed owner mutation recovery; UX; matrix FSR-01. | FSR-01; successful CREATE/COPY discovery also has FSR-13/14. |
| Fresh-session terminal branches incomplete | Added distinct successful CREATE and COPY result discovery, deleted-result projections, retained in-window noncommit discovery, processing status and out-of-window limitation. | Matrix FSR-13–18; API DTO/filter; UX and screen specs. | FSR-13–18. |
| Invalid/missing case references and incomplete mappings | Removed references to nonexistent `CASE-TRACE-*` IDs; added referenced split cases to the matrix and replaced the incomplete mappings with exact registered IDs. | Matrix finding disposition and 41-row traceability table. | All original 41 IDs map below. |
| Cross-document recovery wording differed | Synced the authoritative contract and references in data, security, UX, screen, test, release and owner-tracking documents. | File list below. | All 86 documented cases; none executed. |

## Exact reservation replay and identifiers

`POST /mutation-intents` is a proposed reservation operation. Its new response is `201 MutationIntentReservation`; an exact replay is `200 MutationIntentReservation`. The response body is identical and immutable across those deliveries and declares the same route identity (`requestId` for SAVE; `operationId` for CREATE/COPY), typed authorized scope, `intentId`, `createdAt`, and `notAfter`. Only HTTP status and per-delivery `X-Request-Id`/`traceId` vary. The reservation body has no mutable state and is not proof that the business operation ran or committed.

The business operation has a separate receipt replay: when the existing live receipt matches the route ID, scope, body digest, and fixed deadline, the route returns its declared compact stored result (for COPY, the existing `{operationId,projectId,status:"ACTIVE"}` projection). It does not create a second destination/revision. Changed body/scope/deadline conflicts under the route-specific error. A current recovery state is obtained from the owner-scoped `MutationRecoveryItem` endpoint, never inferred from the immutable reservation response.

Logical identities remain distinct: CREATE/COPY use client `operationId`; SAVE uses client `requestId`; server `intentId` locates a recovery record; `X-Request-Id` equals the RFC `traceId` for one HTTP delivery. Retries retain the original route ID, exact body, scope, and immutable deadline. No new identity is a recovery mechanism while the original outcome remains unresolved.

## Recovery states and discovery

The closed public `MutationRecoveryItem` schema is authoritative in the API specification:

- `PREPARED`: reservation exists; no business body was accepted; `result:null`.
- `IN_PROGRESS`: an admitted attempt is actively controlled by a live worker/transaction; `result:null`; the UI says **Processing**.
- `OUTCOME_UNKNOWN`: no authoritative live worker can settle the outcome and commit/rollback remains unresolved; `result:null`; the UI says **Outcome unknown**.
- `COMMITTED`: immutable terminal result with exactly one kind-matched complete project/revision result; the UI shows the corresponding successful operation.
- `NOT_COMMITTED`: proven terminal noncommit with exactly `{outcome:"NOT_COMMITTED"}`; the UI may show the matching failed operation only from this authoritative evidence.

`state=unresolved` returns PREPARED, IN_PROGRESS, and OUTCOME_UNKNOWN regardless of age. `state=recent` returns those unresolved states plus retained COMMITTED/NOT_COMMITTED records whose immutable reservation `createdAt >= E - R_recent`, inclusive. `R_recent` remains an unapproved owner-controlled duration. Each page has a consistent snapshot and stable `(createdAt,intentId)` ordering; traversal between pages is live, not a multi-page snapshot. A fresh unresolved query includes all currently unresolved records. Receipt expiry alone does not erase retained recovery evidence. Missing/expired evidence, empty lists, and item 404s never establish noncommit. Terminal records outside the approved recent horizon are not guaranteed discoverable to a fresh session without a locator; that limit and retention remain explicit owner decisions.

## Case-by-case disposition of the 63 cases assessed in Milestone 6.29

The following status describes the corrected documentation, not execution. “Retained” means the earlier PASS case remains as written because this remediation found no contradictory evidence. “Corrected” means the earlier PARTIAL/FAIL defect was repaired in the matrix or normative text. Every case remains **UNEXECUTED** and requires implementation-level testing after approval.

| Milestone 6.29 case | Previous status | Updated disposition and reason |
|---|---|---|
| ARC-01 | PASS | Retained: exact ArchiveOnly response and non-claims remain explicit. |
| ARC-02 | PASS | Retained: unsupported stored schema remains separate from decoder loss. |
| ARC-03 | PASS | Retained: only declared HistoricalDecoderUnavailable fields are expected. |
| ARC-04 | PASS | Retained: missing archive is a safe integrity failure before decode. |
| ARC-05 | PASS | Retained: current-head decoder loss remains 503, never archive success. |
| ARC-06 | PASS | Retained: historical derivation is requested and scoped to that revision. |
| ARC-07 | PASS | Retained: digest mismatch preserves source and prevents decoding. |
| ARC-08 | PASS | Retained: invalid profile has no fallback. |
| ARC-09 | PASS | Retained: malformed archive encoding fails before decode. |
| ARC-10 | PASS | Retained: typed saved-input read can skip derivation and reports NOT_EVALUATED. |
| ARC-11 | PASS | Retained: metadata/provenance mismatch suppresses archive and decoder output. |
| CPY-01 | PARTIAL | Corrected: first pre-intent copy is isolated from exact business receipt replay, now tested in CPY-09. |
| CPY-02 | PASS | Retained: archive inspection is non-mutating. |
| CPY-03 | PASS | Retained with explicit proposed-intent mode, valid reservation, G1–G5 pass, and G6 null-root rejection. |
| CPY-04 | PARTIAL | Corrected: explicitly pre-intent route mode, complete caller-supplied typed payload, and verified destination. |
| CPY-05 | PARTIAL | Corrected: proposed-intent mode and exact reservation specified; G7 decoder unavailability is distinct. |
| CPY-06 | PASS | Retained: typed unsupported schema rejects at G7, distinct from decoder availability. |
| CPY-07 | PARTIAL | Corrected: problem extension is mandatory for this authoritative rollback case; item lookup is a separate action. |
| CPY-08 | PARTIAL | Corrected: transport has no response; subsequent item lookup separately returns OUTCOME_UNKNOWN. |
| DR-01 | PASS | Retained: current-head missing decoder preserves saved data and fails safely. |
| DR-02 | PASS | Retained; destination mutation loss-after-preflight branches are added in DR-09/10. |
| DR-03 | PASS | Retained: decoder execution failure remains distinct from unsupported schema. |
| DR-04 | PASS | Retained: relation/pin integrity is checked before decoding. |
| DR-05 | PASS | Retained: historical typed/archive readback mismatch is non-mutating. |
| DR-06 | PASS | Retained: intentional historical retirement remains ArchiveOnly. |
| DR-07 | PASS | Retained: current derived read has explicit successful dependencies. |
| DR-08 | PASS | Retained: transient archive access failure is not corruption. |
| MRC-01 | PARTIAL | Corrected: typed reservation union explicitly includes route identity and scope; no unrelated UUID-inequality assertion. |
| MRC-02 | FAIL | Corrected: declared `requestId` is in the typed reservation body; replay is byte-equivalent immutable reservation, not current state. |
| MRC-03 | FAIL | Corrected: G1–G3 pass, G4 rejects missing intent; no claim that G4/G5 passed and no pointer is emitted. |
| MRC-04 | PASS | Retained: committed result after lost acknowledgment is tied to owner recovery evidence. |
| MRC-05 | PASS | Retained: retained terminal record outlives ordinary receipt; current-head status is not implied. |
| MRC-06 | PASS | Retained: NOT_COMMITTED requires authoritative rollback and delivery fencing. |
| MRC-07 | PASS | Retained: unresolved outcome remains unknown with original identity preserved. |
| MRC-08 | PASS | Retained: lost reservation acknowledgment leaves PREPARED and no body dispatch. |
| MRC-09 | PASS | Retained: exact unresolved state membership and sort are asserted. |
| MRC-10 | PASS | Retained: known locator after evidence expiry returns no-proof 404. |
| MRC-11 | PASS | Retained: foreign locator is uniformly masked. |
| MRC-12 | PASS | Retained: SAVE reservation deadline reuse conflict is exact. |
| MRC-13 | PARTIAL | Corrected: changed source is specified on the reservation request body and original reservation digest; owner checks precede disclosure. |
| MRC-14 | PARTIAL | Corrected: an admitted first body/digest and live receipt are explicit before altered-body replay. |
| MRC-15 | PARTIAL | Corrected: lost-ack reservation branch now explicitly uses CREATE and `operationId`. |
| MRC-16 | PASS | Retained: store outage is 503 and does not classify business outcome. |
| MRC-17 | PASS | Retained: cutoff closure waits for definitive admission fencing. |
| FSR-01 | FAIL | Corrected: queries `state=recent`, with committed SAVE evidence inside the inclusive horizon; unresolved is not used. |
| FSR-02 | PASS | Retained: fresh-session confirmed noncommit uses the authoritative reconciliation item. |
| FSR-03 | PARTIAL | Corrected: no active worker is a precondition; state is OUTCOME_UNKNOWN, not IN_PROGRESS. |
| FSR-04 | PARTIAL | Corrected: query and typed PREPARED projection are exact; UI says Prepared, not Outcome unknown. |
| FSR-05 | PASS | Retained: committed outcome survives receipt expiry when evidence is retained. |
| FSR-06 | PASS | Retained: unavailable evidence never means noncommit. |
| FSR-07 | PARTIAL | Corrected: exact state, page size, cursor sequence, order, and terminal cursor are given. |
| FSR-08 | PARTIAL | Corrected: CREATE deletion projection is typed; COPY deletion has separate FSR-17. |
| FSR-09 | PASS | Retained: owner switch clears prior-owner context and masks lookups. |
| FSR-10 | PASS | Retained: expired SAVE receipt plus retained, fenced noncommit evidence returns NOT_COMMITTED; expiry alone is not proof. |
| FSR-11 | PASS | Retained: unavailable recovery store returns 503 and preserves Outcome unknown. |
| FSR-12 | PASS | Retained: committed SAVE result remains confirmed after revision pruning without restoring content. |
| FLT-01 | PASS | Retained: exact inclusive cutoff is tested. |
| FLT-02 | PASS | Retained: one microsecond before cutoff is excluded without deleting evidence. |
| FLT-03 | PASS | Retained: one microsecond after cutoff is included. |
| FLT-04 | PASS | Retained: recent fails closed without trusted E. |
| FLT-05 | PASS | Retained: unresolved membership is time-independent. |
| FLT-06 | PASS | Retained: invalid immutable timestamp fails whole page and preserves evidence. |
| FLT-07 | PARTIAL | Corrected: exact recent predicate, IDs, cursor continuation, and terminal cursor are explicit. |

## Added case inventory

The 23 additional IDs remain in the detailed matrix; they split, rather than delete, prior scenarios:

| Group | Added case IDs | Purpose |
|---|---|---|
| CPY | CPY-09 | Exact business copy receipt replay returns the original compact result and creates no second destination. |
| DR | DR-09–DR-13 | Destination decoder loss after preflight, uncertain commit, typed unsupported schema, decoder execution error, and saved-input read without derivation. |
| MRC | MRC-18–MRC-26 | Active versus unresolved state, state read after reservation replay, concurrent reservation, key/deadline conflicts, legacy exact receipt replay, and CREATE/COPY reservation loss/replay. |
| FSR | FSR-13–FSR-18 | Fresh-session CREATE/COPY terminal results, active Processing, out-of-horizon limitation and in-window confirmed noncommit. |
| FLT | FLT-08–FLT-09 | Owner-bound cursor rejection and a state transition between live pages. |

## Mapping all 41 original Milestone 6.26 scenarios

Each original identifier below has at least one exact, existing replacement. The listed map is in the matrix's traceability table; every referenced replacement ID is present in the 86-case inventory. All original scenarios remain represented; splits add the indicated negative/state branch.

| Original ID | Replacement IDs | Traceability disposition |
|---|---|---|
| ARC-01 | ARC-01 | Same retained non-head ArchiveOnly behavior. |
| ARC-02 | ARC-02 | Same unsupported stored-schema behavior. |
| ARC-03 | ARC-03 | Same unexpected historical decoder loss with declared fields only. |
| ARC-04 | ARC-04, ARC-07, ARC-08, ARC-09, ARC-11 | Missing bytes, digest, profile, encoding and metadata/provenance failures are separated. |
| ARC-05 | ARC-05 | Same current-head decoder requirement. |
| ARC-06 | ARC-06, ARC-10 | Historical derivation requested versus saved-input-only read. |
| CPY-01 | CPY-01, CPY-09 | First copy and exact successful business replay. |
| CPY-02 | CPY-02 | Archive inspection without mutation. |
| CPY-03 | CPY-03 | Eligible null archive-derived input rejected at G6. |
| CPY-04 | CPY-04 | Separate complete typed payload and destination checks. |
| CPY-05 | CPY-05 | Destination decoder unavailable at G7. |
| CPY-06 | CPY-06 | Unsupported submitted destination schema at G7. |
| CPY-07 | CPY-07, CPY-08 | Proven rollback versus uncertain commit. |
| DR-01 | DR-01 | Current-head decoder absent before execution. |
| DR-02 | DR-02, DR-09, DR-10 | Read decoder loss and mutation decoder loss with proven versus uncertain outcome. |
| DR-03 | DR-03, DR-11, DR-12 | Stored decoder failure, submitted unsupported schema, and current decoder execution failure remain distinct. |
| DR-04 | DR-04, ARC-04, ARC-07, ARC-08, ARC-09, ARC-11 | Raw relation/archive integrity branches are individually exercised. |
| DR-05 | DR-05, CPY-07, CPY-08 | Readback mismatch and copy rollback/uncertain outcome are represented. |
| DR-06 | DR-06, DR-01 | Deliberate historical retirement is contrasted with current head. |
| DR-07 | DR-07, ARC-06, ARC-10, DR-13 | Derived reads and saved-input-only no-derivation path. |
| DR-08 | DR-08 | Transient archive access failure. |
| MRC-01 | MRC-01, MRC-21 | Typed SAVE reservation and concurrent exact CREATE reservation. |
| MRC-02 | MRC-02, MRC-12, MRC-13, MRC-14, MRC-20, MRC-22, MRC-26 | Exact replay and altered route identity/body/deadline conflicts. |
| MRC-03 | MRC-03 | Missing prepared intent rejects at G4. |
| MRC-04 | MRC-04 | Committed SAVE after lost acknowledgment. |
| MRC-05 | MRC-05, MRC-24 | Commit discoverable after ordinary receipt expiry. |
| MRC-06 | MRC-06 | Authoritatively reconciled noncommit. |
| MRC-07 | MRC-07, MRC-19 | Unknown commit and no-live-worker classification. |
| MRC-08 | MRC-08, MRC-15, MRC-25 | SAVE/CREATE reservation acknowledgment loss and exact same-key retry. |
| MRC-09 | MRC-09, FLT-07, FLT-08, FLT-09 | Order, pagination, cursor owner binding, and live transition behavior. |
| MRC-10 | MRC-10, MRC-16 | Expired evidence and temporarily unavailable store. |
| MRC-11 | MRC-11, FSR-09 | Foreign item lookup and account switch. |
| FSR-01 | FSR-01, FSR-13, FSR-14 | Fresh-session SAVE, CREATE and COPY committed outcomes. |
| FSR-02 | FSR-02, FSR-10, FSR-18 | Fresh-session SAVE noncommit via item, expired ordinary receipt, and recent-list discovery. |
| FSR-03 | FSR-03, FSR-15, MRC-18, MRC-19 | Fresh-session processing versus no-worker unresolved. |
| FSR-04 | FSR-04, MRC-08, MRC-15 | PREPARED discovery with route-specific typed identity and no body. |
| FSR-05 | FSR-05, MRC-24 | Committed result after receipt expiry. |
| FSR-06 | FSR-06, MRC-10 | No evidence remains unknown, not noncommit. |
| FSR-07 | FSR-07, FLT-07, FLT-08, FLT-09 | Exact pagination and owner-bound cursor behavior. |
| FSR-08 | FSR-08, FSR-17 | Deleted CREATE and COPY destinations have separate typed projections. |
| FSR-09 | FSR-09, MRC-11 | Owner switch and foreign locator masking. |

## Owner-decision states and dependencies

The recorded states remain exactly: OR-01 Pending; OR-02 Pending; OR-03 Pending; OR-04 Pending; OR-05 Pending; OR-06 Conditional; OR-07 Pending evidence; OR-08 Pending; OR-09 Not authorized.

- **OR-01** still controls owner-facing recovery scope, queue UX, and missing/expired evidence behavior.
- **OR-03** still controls receipt/deadline/retry policy, evidence retention, and whether a terminal `NOT_COMMITTED` may be retried under the same ID. No retention or retry horizon is selected here.
- **OR-05** still controls list filters, cursor semantics/lifetime, and pagination policy.
- **OR-07** still supplies workload/page limits where required; no value is inferred from these cases.
- **OR-08** remains detailed contract approval, separate from prior architectural direction approval, and has not started.
- **OR-09** remains explicit Phase 7 authorization and is Not authorized.

The proposals remain disabled until applicable owner approvals, physical schema/security review, feasibility, user validation, visual-reference approval, and separate implementation authorization are complete.

## Cross-document synchronization

| Document | Synchronized contract |
|---|---|
| `docs/API_SPECIFICATION.md` | Typed reservation response/replay; public recovery DTO; state lifecycle; result projections; filters, ordering, pagination; G4 admission ordering. |
| `docs/DATA_MODEL.md` | Distinct intent/attempt state; same public projections; no state conflation; retention and list semantics. |
| `docs/SECURITY_DESIGN.md` | Stable mutation IDs versus intent locator/delivery trace; owner scoping; public-field minimization; state-specific messages. |
| `docs/UX_FLOWS.md` | State labels and actions; reservation replay versus business replay; fresh-session and unknown-outcome limits. |
| `docs/SCREEN_SPECIFICATIONS.md` | Proposed dashboard recovery states and visible state-specific labels. |
| `docs/TEST_STRATEGY.md` | Matrix count, separate replay types and non-executed implementation test boundary. |
| `docs/RELEASE_CRITERIA.md` | DTO/state/result invariants and 86-case release oracle. |
| `docs/OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_CORRECTIONS.md` | Summary now points to the revised canonical state model and detailed matrix. |
| `docs/OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md`, `docs/OWNER_DECISIONS_REQUIRED.md`, `docs/OPEN_QUESTIONS.md` | Proposal status and owner dependencies retained. |
| `docs/PROJECT_STATUS.md` | Current correction, scope, evidence boundary, and next independent review. |

The prior Milestone 6.29 audit report remains unchanged as historical evidence. The detailed original matrix still contains every original 63 ID, plus 23 unique additional IDs. The 31 Milestone 6.24 cases are not edited by this milestone.

## Integrity and evidence classification

PowerShell `Get-FileHash -Algorithm SHA256` verified the current fixture bytes against the baselines recorded in the Milestone 6.29 audit and prior preservation section:

| File | Recorded and observed SHA-256 | Meaning |
|---|---|---|
| `docs/OD_R3_OD_R4_CLOCK_READ_RECOVERY_FINAL_CORRECTIONS.md` | `04BDF79C6AF9B46E650BA61B7B7945239CED7C6A6512A8541B7CDCCB515FF6A9` | Milestone 6.24 acceptance-case document; its 31 cases remain byte-identical. |
| `docs/CONFIGURATION_FINGERPRINT_VECTORS.json` | `52BE1DABAF3D168384017341C74AB2E137AC34F8286E70788623B98E0E4B7565` | 29 positive envelope fixtures; byte preservation only. |
| `docs/CONFIGURATION_FINGERPRINT_INPUT_VECTORS.json` | `27BCB85FA5EE4678E92951DF44B3E74BE150DECEA47DA502CCE18EAEB1997775` | Positive and rejection fixture definitions; byte preservation only. |

All 38 positive expectations and 17 rejection mappings are preserved as definitions. Digest agreement does not prove a production canonicalizer or executed rejection behavior. The 31 Milestone 6.24 cases remain unchanged. This correction has not run application, database, browser, Playwright, acceptance, or feasibility tests. No implementation or production evidence is claimed.

## Changed files

- `docs/API_SPECIFICATION.md`
- `docs/DATA_MODEL.md`
- `docs/SECURITY_DESIGN.md`
- `docs/UX_FLOWS.md`
- `docs/SCREEN_SPECIFICATIONS.md`
- `docs/TEST_STRATEGY.md`
- `docs/RELEASE_CRITERIA.md`
- `docs/OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_CORRECTIONS.md`
- `docs/OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md`
- `docs/OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md`
- `docs/OWNER_DECISIONS_REQUIRED.md`
- `docs/OPEN_QUESTIONS.md`
- `docs/PROJECT_STATUS.md`
- `docs/OD_R3_OD_R4_RECOVERY_PROJECTION_AND_ACCEPTANCE_CORRECTIONS.md`

## Verification and next step

The reservation/result distinction, MRC-03 gate ordering, recovery state lifecycle, DTO result shapes, `unresolved`/`recent` membership, all 86 case IDs, and all 41 original-to-replacement mappings are checked in the repository documents. Fixture hashes match the recorded baselines. Cross-document references and owner states are checked. These checks verify documentation only.

The package is **not declared ready for owner review**. Next milestone: a fresh independent documentation re-audit by a reviewer who did not author Milestones 6.26, 6.28, or 6.30. That review must challenge the normative text and matrix, confirm all 41 mappings and 86 cases, and preserve the prior audit history. OR-08, production implementation, feasibility activity, and Phase 7 remain unauthorized.
