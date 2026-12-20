# OD-R3 / OD-R4 Archive Response and Recovery Corrections

**Status:** Documentation-only contract proposal. Five Milestone 6.25 findings are specified below, but the durable mutation-recovery API/record requires owner approval and is not implemented. Acceptance cases are requirements, not results. The nine OR statuses are unchanged. Phase 7 / Milestone 7 is **NOT READY** and unauthorized; OR-08 has not started.

**Superseded current-contract note:** the recovery-state summary in this earlier milestone used `NOT_COMMITTED` as a logical operation state. It is retained as historical milestone evidence only. The current normative model separates intent and attempt states: attempt `NOT_COMMITTED` is immutable per-attempt evidence; the default terminal intent state is `CLOSED_NOT_COMMITTED`. See [API Specification](API_SPECIFICATION.md#proposed-owner-mutation-recovery-pending-owner-approval), [Data Model](DATA_MODEL.md#proposed-durable-mutation-recovery-record-owner-approval-pending), and [Milestone 6.32 corrections](OD_R3_OD_R4_RECOVERY_DTO_LOOKUP_LIFECYCLE_CORRECTIONS.md).

## Scope and authoritative documents

This document addresses DEC-07, DEC-13, DEC-14, REC-01 and REC-08 in the [Milestone 6.25 independent audit](OD_R3_OD_R4_CLOCK_READ_RECOVERY_FINAL_INDEPENDENT_REAUDIT.md). Normative clauses are in [API specification](API_SPECIFICATION.md#archive-verification-without-a-typed-decoder), [data model](DATA_MODEL.md#proposed-durable-mutation-recovery-record-owner-approval-pending), [security design](SECURITY_DESIGN.md#input-and-output-controls), [UX flows](UX_FLOWS.md#save-validation-and-concurrency-recovery), [screen specifications](SCREEN_SPECIFICATIONS.md#p1-projects-dashboard), [test strategy](TEST_STRATEGY.md#frontend-and-browser-checks), and [release criteria](RELEASE_CRITERIA.md#verification-evidence). The prior 31 Milestone 6.24 cases and both fingerprint fixture files are left unchanged.

## Correction A — DEC-07: exact verified archive-only historical response

### Contract

For a retained non-head history GET only, when the archive reader verifies the exact UTF-8 canonical bytes, fingerprint, canonical profile, common studio/schema/derivation identifiers and schema-independent owner-scoped provenance, but the recognized historical schema has no semantic decoder because it was intentionally retired, return **HTTP 200 `ArchiveOnly`**. The response is read-only and has no editable or typed inputs.

`ArchiveOnly` is a `Snapshot` union member with all fields required and no optional fields: common `studio`, `studioSchemaVersion`, `derivationVersion`, `template`, and `configurationFingerprint`; `configuration:null`; `resolvedReferences:null`; `derived:null`; `compatibility:{status:"ARCHIVE_ONLY",code:"SEMANTIC_INTERPRETATION_UNAVAILABLE"}`; `archiveVerification:{status:"VERIFIED",digest:<the same Fingerprint as configurationFingerprint>,utf8ByteLength:<length of exact retained UTF-8 bytes>}`; `metadataVerification:{status:"VERIFIED"}`; `canonicalProfile`; and exact `retainedSnapshot` text. Both verification markers mean the named checks only; a matching digest does not verify semantic meaning.

This differs from: successfully decoded history (`200 Available` or `SavedInputsOnly` with typed inputs); a stored schema not supported by the registry (`200 SchemaUnavailable`, `UNSUPPORTED_CONFIGURATION`); a recognized schema whose decoder is unexpectedly unavailable (`200 HistoricalDecoderUnavailable` with a private incident); corrupt/missing archive or inconsistent required metadata (`500 INTERNAL_ERROR`); transient required read failure (`503 SERVICE_UNAVAILABLE`); and an unavailable current-head decoder (`503 CURRENT_DECODER_UNAVAILABLE`, never archive-only). No `ArchiveOnly` response is permitted for the current head.

It establishes only byte/digest and schema-independent metadata/provenance integrity. It does **not** establish semantic validity, editable decoding, derivation, validation, preview eligibility or export eligibility. Retained archive material may be inspected/preserved as read-only history. V1 has no raw archive download, archive restore, metadata-only copy or archive-to-draft endpoint.

UX uses **Archive only** and “The saved archive passed byte and metadata checks. Its meaning cannot be interpreted or edited here.” Do not expose edit, validation, preview, instructions or export actions for that response. Unsupported schema, unexpected missing decoder and archive corruption retain distinct explanations/statuses.

## Correction B — DEC-13: submitted schema versus decoder and archive-only copy

### Submitted schema

API G7 is authoritative. A caller-submitted unsupported `studioSchemaVersion` returns `400 UNSUPPORTED_CONFIGURATION`, field pointer `/studioSchemaVersion`, one safe RFC 9457 problem, before capacity, receipts, pins, counters or project/revision writes. It is not `CURRENT_DECODER_UNAVAILABLE`.

`503 CURRENT_DECODER_UNAVAILABLE` means the submitted tuple is otherwise admissible but a required current/destination decoder cannot be verified at runtime. An unexpectedly missing historical decoder is the retained non-head `HistoricalDecoderUnavailable` response only after archive checks. Unsupported stored historical schema remains `SchemaUnavailable`. These cases do not substitute for one another.

### Copy from archive-only history

The sole route is `POST /projects/{projectId}/copies`, where `{projectId}` is the source project. It creates a server-ID destination with version 1 and returns `201 {project,revision}`. The body is the existing `Copy` shape; destination studio is the owned source studio and `configuration.studio` must match. Its logical ID is `operationId`, scoped by owner and COPY kind; source path and complete request are included in the digest. No singular `/copy` alias or historical-revision selector exists. It requires a complete typed destination `configuration` plus its existing schema/resource/template/pin context. It does not treat `retainedSnapshot` as a typed source. For a new eligible identity, submitting the archive response's `configuration:null` fails at G6 with `400 VALIDATION_FAILED`, pointer `/configuration`; earlier G1–G5 checks (including owner/source authorization and receipt replay/reuse) retain precedence. The failure creates no business receipt, destination, revision, pin, counter, or generation side effect. A complete typed payload with unavailable destination decoder fails separately at G7 with `503 CURRENT_DECODER_UNAVAILABLE`. A source archive can still be inspected through its read-only historical GET.

A client may submit a separate, already-frozen full typed payload under the existing copy/conflict-copy policy even if the source head/history decoder is now retired; the server still checks source owner/studio and the exact submitted destination tuple, pins and template rules. The server does not assert that this payload was semantically decoded from the archive. A newly created current head must pass destination decoder availability and exact readback checks before atomic commit. No approved copy capability or pin policy is removed or broadened.

## Correction C — DEC-14: decoder and integrity failures are distinct

API **Historical readability and execution** orders R3 archive/profile/digest/common metadata and raw relational identity/pin checks before R4 decoder execution. Typed relational-to-archive comparison follows decoding. A decoder cannot suppress, repair, normalize or replace an R3 failure; a mismatch discovered after decode remains an integrity failure.

| Condition | Required response | Retry, preservation and side effects |
|---|---|---|
| Caller-supplied unsupported schema | `400 UNSUPPORTED_CONFIGURATION` at `/studioSchemaVersion` | Correct request; reject before side effects. |
| Current-head or otherwise admissible destination decoder absent before execution/commit | `503 CURRENT_DECODER_UNAVAILABLE` | Preserve bytes; current head has no archive fallback. No destination/head/revision/pin/counter/receipt commit. Retry only after compatible decoder restoration and verification; fence affected tuple/writes/migration. |
| Recognized retained non-head schema, decoder intentionally retired | `200 ArchiveOnly` after successful R3 checks | Read-only archive; no semantic or editable claim. |
| Advertised historical decoder unexpectedly missing/unloadable | `200 HistoricalDecoderUnavailable` after successful R3 checks | Read-only archive and private incident; retry after decoder restoration, without substituting versions. |
| Historical schema not supported by closed registry | `200 SchemaUnavailable` after successful R3 checks | Read-only retained archive; no typed input. |
| Decoder present but errors interpreting saved data, or typed readback mismatches verified archive | `500 INTERNAL_ERROR` | Preserve source rows/bytes; fence affected current tuple, writes and migration pending verified recovery. No silent rewrite; read retry only after recovery. |
| Required archive/digest/metadata/raw relation missing, corrupt or inconsistent before decoder | `500 INTERNAL_ERROR`; decoder is not invoked | Preserve evidence and fence affected head/tuple/activation. Operational recovery required. |
| Required storage temporarily unavailable before integrity completes | `503 SERVICE_UNAVAILABLE` | Do not call it corrupt or verified; read retry is safe after recovery. |
| New mutation detects typed readback/integrity failure before commit | `500 INTERNAL_ERROR`; roll back all business effects | Preserve prior saved state; do not create partial destination/head/pins/counters/receipt. Fence affected tuple. If rollback is uncertain, client remains **Outcome unknown**; no new ID. |
| Integrity and typed readback succeed | `200 Available` or `SavedInputsOnly` according to operation/request | Return only verified data. Derivation remains a separate stage and may have its own variant. |

These statuses describe distinct evidence. Historical decoder absence after successful R3 is not a 500, and integrity failure is never downgraded to a decoder-unavailable archive response. Recovery does not overwrite or delete the original corrupted material.

## Correction D — REC-01: owner-scoped reconciliation beyond receipt TTL

### Proposed durable identity and lifecycle

The data model and API now specify a **proposed** `mutation_recovery_record` plus per-delivery attempts. This is a logical design only, not an approved physical schema, migration or API rollout. It retains owner, kind, server-generated intent ID, the existing scoped mutation ID, project/source scope, fixed deadline, request-encoding/hash per attempt, state and minimal result identifiers/timestamps. It stores no body, configuration, credentials or resource contents and has no cascading project FK. Existing receipts remain unchanged and continue to govern replay; the recovery record is distinct and must outlive a receipt to reconcile its result.

Proposed flow requires durable `POST /mutation-intents` before mutation content is sent. A successful reservation returns `201 PREPARED`; exact reservation replay returns `200`. A lost reservation acknowledgment cannot be followed by mutation content because the client only dispatches after the acknowledgment. After recovery, an authenticated owner can use `GET /mutation-recovery` or `GET /mutation-recovery/{intentId}` without the original browser state. Collection ordering is `(createdAt ASC,intentId ASC)`; cursor binds owner and query. Every read applies the authenticated owner predicate. No/foreign/unavailable entry is not evidence by itself.

State/result rules:

- **PREPARED:** Server durably reserved the owner-scoped identity but has not accepted a mutation body. It is not an operation success or a confirmed failure while its deadline remains open.
- **IN_PROGRESS:** At least one admitted delivery is actively controlled by a live worker/transaction that can still settle the operation. This means processing, not an unknown commit.
- **OUTCOME_UNKNOWN:** No authoritative live worker remains and commit/rollback is unresolved. HTTP 200 recovery response reports this state; no retry/new ID is enabled.
- **COMMITTED:** Business state, existing receipt and ledger outcome commit atomically. HTTP 200 returns only result project/revision metadata. If project was deleted, `projectState:DELETED`; if the saved revision was pruned, `revisionState:PRUNED`. The record proves the operation committed but does not restore deleted/pruned content or imply the result remains head.
- **NOT_COMMITTED:** Allowed only after the attempt is authoritatively rolled back, no old writer/delivery can still commit, or a prepared-only intent passes its trusted fixed deadline and the server proves no body was admitted. HTTP 200 returns terminal metadata. A test harness or missing receipt is insufficient.
- **No matching/expired evidence:** item lookup is uniform `404 OPERATION_NOT_FOUND`; the UI displays **Outcome unknown** for a known prior action. A missing/expired record never proves noncommit.

The ledger attempt result is changed to `COMMITTED` in the same database transaction as project/revision/head/pins and the existing receipt. A confirmed rollback is finalized in a separate durable reconciliation transaction after transaction outcome and writer fencing are proven. Any uncertainty remains unresolved; no timeout, unavailable receipt or stale head comparison proves rollback. Same-ID retries, if approved and eligible under OR-03, create another attempt under the same intent and exact body/deadline; they cannot create a second destination/revision. No new mutation identity is issued while the original remains unresolved.

Keep `PREPARED`, `IN_PROGRESS` and `OUTCOME_UNKNOWN` evidence until no delivery/transaction can commit. Terminal evidence must outlive the associated receipt and accepted retry windows by a separate owner-approved recovery period. Exact finite terminal retention, recovery-history scope and account-deletion retention remain pending OR-01/OR-03; do not select a duration here. If terminal evidence is no longer available, preserve **Outcome unknown**, disable retry and do not claim the outcome can be recovered. An owner-only result may survive project deletion only as content-free metadata consistent with the existing deletion decision.

### Exact proposed responses

`POST /mutation-intents` returns `201 MutationIntentReservation` for a new reservation and `200 MutationIntentReservation` for an exact replay. Both use the identical immutable, kind-specific body declared in the [API contract](API_SPECIFICATION.md#proposed-owner-mutation-recovery-pending-owner-approval), including route identity and typed authorized scope; only HTTP status and per-delivery correlation differ. This is reservation replay, not a mutation-result replay. A repeated business-route request with a live exact receipt returns the compact stored result specified by that mutation route. Invalid reservation shape/scope is `400 VALIDATION_FAILED`; missing/foreign project/source remains uniform 404; conflicting reuse is `409 IDEMPOTENCY_KEY_REUSED` for SAVE or `409 OPERATION_ID_REUSED` for CREATE/COPY; closed deadline is `409 MUTATION_WINDOW_CLOSED`, invalid/far-future deadline is `400 VALIDATION_FAILED` at `/notAfter`, and untrusted time is generic `503 SERVICE_UNAVAILABLE`. Actual mutation without a matching prepared intent is proposed `409 MUTATION_INTENT_REQUIRED`, before attempt or business side effects.

Recovery item/list responses use the closed `MutationRecoveryItem` union and exact result projections in the [API contract](API_SPECIFICATION.md#proposed-owner-mutation-recovery-pending-owner-approval). `COMMITTED`, `NOT_COMMITTED` and `OUTCOME_UNKNOWN` are operation states, not claims inferred from HTTP success alone. PREPARED means no body accepted; IN_PROGRESS means a live controlled worker exists; OUTCOME_UNKNOWN means no such worker can settle an unresolved outcome. `404 OPERATION_NOT_FOUND` and an empty queue do not prove that a prior identity committed or failed. All recovery endpoints are authenticated, CSRF/Origin-protected as applicable, owner-scoped, safe against foreign enumeration, and `Cache-Control: no-store`.

### Safe interim before approval/implementation

Existing API contracts remain in force until owners approve this design. No durable recovery queue is currently promised. If browser context or receipts are absent and no authoritative correlated result exists, the client displays **Outcome unknown**, offers no new-ID retry, and must not report success/failure from current head equality, 404, empty history or fixture knowledge. A genuinely distinct operation requires explicit owner-approved recovery UX/disclosure. No code or migration is authorized by this design document.

## Correction E — REC-08: fresh-session recovery without browser state

After owner approval and implementation of the proposed intent ledger, each authenticated application start loads only that owner’s `GET /mutation-recovery` results. Browser memory/session/local storage may improve same-tab continuity but is not the discovery authority. A fresh browser/device session can list intents by server identity and reconcile committed, noncommitted or unknown outcomes.

For an active project, a committed save result can link to the current project; it must not claim its exact saved revision remains head or available. A committed create/copy whose result project is deleted is displayed as completed/deleted with no reopen or restore action. A pruned revision remains proof of commit but has no restored content. V1 has no archived-project lifecycle; retained historical revisions remain separate. If the result project is inaccessible/foreign, apply uniform not-found and disclose no metadata. Multiple entries use the stable server order and cursor policy under OR-05.

The fresh-session UI uses state-specific language: PREPARED shows **Prepared — no mutation body accepted**; IN_PROGRESS shows **Processing**; OUTCOME_UNKNOWN shows **Outcome unknown**; NOT_COMMITTED alone may show **Save failed** (or the matching Create/Copy wording); COMMITTED shows the operation-specific successful result. A `404`, empty list, expired record, unavailable database, or owner-account mismatch cannot be rendered as failed. If evidence is unavailable, use: “No recoverable operation record is available. This does not establish whether the earlier action completed.” Offer no retry when the request body/identity cannot be reconstructed. After terminal evidence expiry, no discovery guarantee is made unless the owner approves a longer retention period.

This contract requires OR-01 approval for owner-facing queue and UX, OR-03 approval for terminal evidence retention/retry boundary, and OR-05 pagination approval. Until then, the safe interim in the preceding section applies. No owner state is changed.

## Acceptance cases

**Specified, not executed.**

The 41 original IDs are preserved. The authoritative [updated acceptance-case matrix](OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md#acceptance-case-matrix) now contains the original 63 cases plus 23 added split/recovery cases (86 total). It supersedes the summary table below wherever state projections, admission modes, case preconditions, or results differ. Only authoritative server/wire evidence may justify **Saved** or **Save failed**; harness-only knowledge never does. Owner-selected limits remain parameters, not approvals. None of the cases has been run.

| ID | Setup and server evidence | Exact response | User-visible result | Prohibited side effects |
|---|---|---|---|---|
| ARC-01 | Owned retained non-head; recognized schema decoder intentionally retired; archive bytes/digest and common metadata/provenance verify. | `200 ArchiveOnly`, all declared fields, digest equals `configurationFingerprint`, exact UTF-8 byte length. | **Archive only** and exact read-only explanation. | No typed input, validation, preview, export, edit or current-head fallback. |
| ARC-02 | Owned retained non-head; stored schema is outside supported registry; R3 archive verified. | `200 SchemaUnavailable`, `UNSUPPORTED_CONFIGURATION`. | Unsupported historical schema message; archive read-only. | No attempt to decode with a newer schema. |
| ARC-03 | R3 verifies; historical decoder was advertised compatible but is missing/unloadable. | `200 HistoricalDecoderUnavailable` with the declared wire fields only: common snapshot context/fingerprint/template, null configuration/references/derived, compatibility marker, canonicalProfile, retainedSnapshot. No archiveVerification or metadataVerification response fields. | History can be read under the R3 server guarantee; no semantic/editable claim. | No decoder substitution or semantic/corruption claim. |
| ARC-04 | R3 discovers that the retained archive bytes are missing before decoder call. | `500 INTERNAL_ERROR`. | Safe integrity error; no “Archive only” success. | Decoder invocation, archive body return, rewrite/deletion, business side effects. |
| ARC-05 | Owned current head has intact archive but decoder missing. | `503 CURRENT_DECODER_UNAVAILABLE`. | Reopen unavailable; retain saved data. | Archive-only current-head success or default/revision substitution. |
| ARC-06 | Owned retained non-head; request includes `includeDerived=true`; R3/R4 and requested derivation succeed. | `200 Available`. | Read-only historical typed inputs with derived response for that revision. | Historical edit/restore or current-head export. |
| CPY-01 | `POST /projects/{projectId}/copies` with owned source, complete typed `Copy` body, admissible target pins and verified target decoder/readback. | `201 {project,revision}`; returned project ID differs from source and is destination. | **Project copied**, open returned destination. | Source modification or duplicate destination on exact replay. |
| CPY-02 | User inspects archive-only source without submitting a copy. | `200 ArchiveOnly`. | Read-only archive message. | Project, revision, receipt, pin or counter writes. |
| CPY-03 | Proposed-intent mode with valid COPY reservation; G1–G5 pass; request submits `configuration:null`. | G6 `400 VALIDATION_FAILED`, pointer `/configuration`, mandatory `mutationOutcome:"NOT_COMMITTED"`. | Recovery attempt is finalized NOT_COMMITTED; no business receipt, destination, revision, pin, counter or generation effects. | Preserve original operationId/body/deadline; see the authoritative split cases for legacy/no-intent G4 precedence. |
| CPY-04 | Source’s historical decoder is retired, but client supplies a separate complete frozen typed payload; owner/studio and all existing admission rules pass; target decoder is verified. | `201` under existing copy contract. | **Project copied**; destination is editable. | Claim that archive hash supplied semantic input; source pin substitution. |
| CPY-05 | Submitted destination tuple is otherwise admissible; destination decoder missing before commit. | `503 CURRENT_DECODER_UNAVAILABLE`. | Copy unavailable pending restoration. | Project/head/revision/pin/counter/receipt commit. |
| CPY-06 | Caller submits unsupported destination schema. | G7 `400 UNSUPPORTED_CONFIGURATION` at `/studioSchemaVersion`. | Schema correction error. | Map to 503 or any business side effect. |
| CPY-07 | Target decoder exists, but readback mismatches before commit and server authoritatively confirms rollback/no remaining delivery. | `500 INTERNAL_ERROR` with `mutationOutcome:"NOT_COMMITTED"`. | Confirmed **Save failed**/copy failed. | Partial destination/head/revision/pins/counters/receipt; rewriting source data. |
| CPY-08 | Same readback mismatch, but commit outcome cannot be established. | No terminal mutation response is asserted; owner recovery lookup returns `200 OUTCOME_UNKNOWN`. | **Outcome unknown**; preserve original `operationId`, body and deadline. | New ID, confirmed failure, or partial committed state. |
| DR-01 | Current head decoder missing before decode starts; R3 archive otherwise valid. | `503 CURRENT_DECODER_UNAVAILABLE`. | Current head cannot reopen. | ArchiveOnly fallback. |
| DR-02 | Current-head decoder passes the availability probe but becomes unavailable before invocation. | `503 CURRENT_DECODER_UNAVAILABLE`. | Current head remains preserved; restore/verify decoder before retry. | Archive fallback, input rewrite, mutation side effect. |
| DR-03 | Advertised decoder is present and invoked but fails to interpret an integrity-verified stored current-head input. | `500 INTERNAL_ERROR`; safe incident response. | No editable result; current head preserved and affected tuple fenced pending recovery. | Treat as unsupported submitted schema, normalize/replace bytes, or substitute decoder. |
| DR-04 | R3 archive/raw relation integrity fails before decoder. | `500 INTERNAL_ERROR`; assert decoder was not invoked. | Integrity incident state. | Decoder concealing failure, return of unverified archive, writes. |
| DR-05 | Historical typed decoder returns data that fails exact readback comparison after R3. | `500 INTERNAL_ERROR`. | No typed result; preserve archive/rows for repair. | Returning decoder result as authoritative or rewriting either representation. |
| DR-06 | Recognized retained non-head schema was deliberately retired; R3 succeeds. | `200 ArchiveOnly`. | Archive only, read-only. | Current-head fallback or execution claim. |
| DR-07 | Owned current typed GET sets `includeDerived=true`; R3/R4 and all requested derivation succeed. | `200 Available`. | Typed current input and derived output. | Claim that this proves validation/export eligibility beyond response contract. |
| DR-08 | Archive or relational read is temporarily unavailable; server cannot verify integrity. | `503 SERVICE_UNAVAILABLE`. | Retryable read/service-unavailable message. | Treat as corrupt, return ArchiveOnly, or create persistent repair writes. |
| MRC-01 | Authenticated owner reserves a typed route identity/scope under POST /mutation-intents; project/source checks pass. | `201 MutationIntentReservation` echoes stable ID/scope and immutable timestamps. | Intent PREPARED; no business body sent. | Project/revision/pin/business receipt effects. |
| MRC-02 | Repeat exact SAVE reservation with same owner/project `requestId` and deadline. | `200` exact same immutable reservation body, including requestId; no mutable state. | No second intent; current state requires separate item GET. | Body dispatch or business writes. |
| MRC-03 | Proposed-intent mode; SAVE body has valid identity/open deadline but no prepared intent; G1–G3 pass and G4 finds no receipt. | G4 `409 MUTATION_INTENT_REQUIRED`, no field pointer. | No attempt or business effect. | Assert G5–G10 did not run. |
| MRC-04 | Save commits atomically with recovery state, but HTTP acknowledgment is lost while receipt is live. | Owner recovery lookup `200 COMMITTED` with same result identity. | **Saved** with revision result. | Infer from body equality; new mutation ID. |
| MRC-05 | Mutation committed, ordinary receipt expires, recovery terminal evidence remains retained. | `200 COMMITTED` from recovery record. | Show original success; do not imply revision is still head. | Recreate mutation or lose commit identity due receipt cleanup. |
| MRC-06 | Mutation transaction rollback is proven and all deliveries/old writers are fenced. | `200 NOT_COMMITTED` from reconciliation. | **Save failed** with safe correction action. | Harness-only proof, new ID while an attempt remains possible. |
| MRC-07 | Commit/rollback cannot be proven; receipt lookup absent/uncertain. | `200 OUTCOME_UNKNOWN`. | **Outcome unknown**; Check status only. | Negative claim, new-ID retry, receipt-based inference. |
| MRC-08 | Intent reservation commits but its acknowledgment is lost; client has not received 201/200 and therefore did not dispatch the body. | Owner's unresolved list returns `200` with that exact `PREPARED` intent. | Preparation is pending; no business mutation was sent. | Business receipt/project/revision/pin effects or a new identity. |
| MRC-09 | Multiple unresolved intents exist for same authenticated owner across create/copy/save. | `200` unresolved list in stable `(createdAt,intentId)` order, owner-bound cursor. | Separate rows with route-specific IDs. | Cross-owner rows, coalescing or cursor scope crossover. |
| MRC-10 | Terminal recovery record expired; owner requests its known `intentId`. | `404 OPERATION_NOT_FOUND`. | **Outcome unknown** with the no-record explanation. | Treat missing evidence as noncommit. |
| MRC-16 | Recovery store is temporarily unavailable during owner lookup. | `503 SERVICE_UNAVAILABLE`. | **Outcome unknown**; check later, no new identity. | Treat outage as not found/noncommit. |
| MRC-11 | Another authenticated owner guesses a valid intent UUID. | Uniform `404 OPERATION_NOT_FOUND`; no owner metadata. | No record disclosed. | Side-channel leakage or cross-owner access. |
| FSR-01 | SAVE committed and acknowledgment was lost; fresh owner session has no local storage; record is retained and within R_recent. | `200 state=recent` list includes COMMITTED SaveRecoveryItem and exact result metadata. | **Saved**; link only to owned active project. | Expecting it in unresolved or outside R_recent; claim revision remains head. |
| FSR-02 | Authoritative rollback and no remaining delivery are recorded before fresh session. | `200 NOT_COMMITTED`. | **Save failed**. | Report failure based solely on hidden DB-fixture state. |
| FSR-03 | No live worker remains and transaction outcome remains uncertain after reload. | `200 MutationRecoveryItem` OUTCOME_UNKNOWN with `result:null`. | **Outcome unknown**; Check status. | Confusing with IN_PROGRESS, retry/new ID or success/failure assertion. |
| FSR-04 | Fresh authenticated session has no local context and a PREPARED CREATE record exists; query unresolved. | `200 {items:[CreateRecoveryItem(PREPARED)],nextCursor:null}`. | Show **Prepared — no mutation body accepted**; no draft body disclosed. | Require browser context or resend unavailable draft body. |
| FSR-05 | Receipt expired; retained owner ledger proves commit. | `200 COMMITTED` with committed result metadata. | Operation-specific success; do not imply revision still current. | Recreate mutation or infer current-head status. |
| FSR-06 | Terminal recovery evidence expired; owner queries known locator. | `404 OPERATION_NOT_FOUND`. | **Outcome unknown** and no retry. | Claim outcome from head comparison, empty queue, 404 or timeout. |
| FSR-07 | Owner has exactly three unresolved rows and requests limit 2; no concurrent changes. | Two 200 pages return two then one item ordered `(createdAt,intentId)`, with terminal `nextCursor:null`. | Distinct owner entries. | Merge intents, omit/duplicate an item, or rely on unspecified page size. |
| FSR-08 | CREATE committed; destination later deleted; owner knows intentId. | `200 CreateRecoveryItem` COMMITTED with project DELETED. | Commit remains confirmed; no open/restore action. | Treat deletion as noncommit or expose deleted content. COPY deletion is separate FSR-17. |
| FSR-10 | Save receipt expired; retained ledger proves rollback and fences all deliveries. | `200 NOT_COMMITTED`. | Confirmed failure from server evidence. | Receipt expiry treated as proof, or new attempt while an old delivery remains possible. |
| FSR-11 | Receipt and ledger lookup are unavailable due to recovery-store outage. | `503 SERVICE_UNAVAILABLE`. | **Outcome unknown**; no retry/new ID. | Treat outage as noncommit. |
| FSR-12 | Save committed; project remains active but that revision is later pruned. | `200 COMMITTED`, `projectState:ACTIVE`, `revisionState:PRUNED`. | Show historical success without opening/restoring the revision. | Treat pruning as noncommit or claim revision is available. |
| FSR-09 | User changes account or queries another owner's recovery UUID. | Owner list excludes it; item lookup is uniform 404. | No foreign context shown. | Cross-account operation names, status, project IDs or timestamps. |

The new matrix preserves each original case ID, assigns unique IDs to split branches, and explicitly maps all 41 IDs to exact replacements. It now contains 86 unique cases. The proposed `recent` filter has explicit boundary, trust, timestamp-integrity, pagination and state-transition cases. See the targeted report's traceability table and full expanded matrix; do not use this summary table to infer execution results.

## Owner decisions and authorization boundary

The recovery views are `state=unresolved` and `state=recent`. Unresolved includes all PREPARED/IN_PROGRESS/OUTCOME_UNKNOWN records regardless of age. Recent includes those plus retained terminal records with `createdAt >= E - R_recent` (inclusive), using trusted non-regressing PostgreSQL E and immutable reservation time. `R_recent` has no approved value; recent requests fail closed with 503 when time trust is unavailable. See the API filter definition and added FLT cases in the [targeted corrections](OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md#5-proposed-recent-filter-semantics).

The current owner states remain: OR-01 Pending; OR-02 Pending; OR-03 Pending; OR-04 Pending; OR-05 Pending; OR-06 Conditional; OR-07 Pending evidence; OR-08 Pending; OR-09 Not authorized. This correction adds no approval.

- **OR-01:** approve or edit the owner-visible recovery queue, two-step intent preparation, user wording, missing-record state and separate-action policy.
- **OR-03:** choose the receipt TTL, fixed deadline/retry policy and terminal recovery-evidence retention relationship. Pending/unknown entries cannot expire while a delivery could commit; exact terminal duration remains unselected.
- **OR-05:** approve pagination/cursor behavior for recovery discovery.

No decisions alter approved copy/pin policy. All production operations remain gated on detailed OD-R3/OD-R4 approval, feasibility, cross-studio user validation, visual-reference approval and separate implementation authorization.

## Cross-document consistency and verification

Updated the API response union/gates and route/identifier/filter contract; data-model recovery state/projections; security owner isolation; UX/screen states; test/release mapping; owner decision/open-question records; and project status. All 41 original cases are mapped into the [86-case expanded acceptance matrix](OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md#acceptance-case-matrix). The 31 WMR/DEC/REC cases in Milestone 6.24 and both fingerprint fixtures remain unchanged; the 17 rejection mappings remain unexecuted requirements.

The API proposal, queue schema, product screens and tests all say **proposed/pending approval**. Prior to owner approval, the existing safe rule remains: if the original identity/result is unavailable, keep **Outcome unknown**, do not generate a fresh ID for retry, and do not claim the recovery queue is implemented.

No implementation, migration, database, browser, Playwright or feasibility test was run. These acceptance cases are specified only. No source code or infrastructure was changed.

## Changed files

Created this report and `docs/OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md`. Updated: `docs/API_SPECIFICATION.md`, `docs/DATA_MODEL.md`, `docs/SECURITY_DESIGN.md`, `docs/UX_FLOWS.md`, `docs/SCREEN_SPECIFICATIONS.md`, `docs/TEST_STRATEGY.md`, `docs/RELEASE_CRITERIA.md`, `docs/OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md`, `docs/OWNER_DECISIONS_REQUIRED.md`, `docs/OPEN_QUESTIONS.md`, and `docs/PROJECT_STATUS.md`.

## Remaining limitations and next milestone

The owner recovery ledger/API is only a proposed design. Its physical mapping and migration require separate review; OR-01, OR-03 and OR-05 must respond without changing their recorded statuses. Until then, fresh-session discovery is not guaranteed and missing evidence remains unknown. The database durability/promotion, watermark, decoder, studio feasibility, workload, user-validation and release gates remain outstanding. Next step: independent re-audit of this document and the changed normative sections, then owner review; do not begin OR-08 or Phase 7.
