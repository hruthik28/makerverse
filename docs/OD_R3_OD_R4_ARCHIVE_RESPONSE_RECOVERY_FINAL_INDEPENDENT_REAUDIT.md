# Milestone 6.29 final independent re-audit of OD-R3 / OD-R4 archive response and recovery

**NOT READY FOR OWNER REVIEW**

The plural copy route, historical wire variants, G6 null rejection and inclusive recent cutoff are now specified. The proposed recovery contract still gives incompatible answers about reservation replay, gate order, in-flight state and discovery of committed results. The 63 rows and 41 map entries exist, but several original scenarios lack an exact replacement. OR-08 must not begin. Phase 7 / Milestone 7 remains NOT READY and unauthorized.

## Reviewer independence and scope

I received a fresh reviewer assignment and did not participate in drafting Milestone 6.26 or 6.28. That declaration rests on the assignment and this review session. External authorship history cannot independently prove it. I compared the local governing documents, cases, historical assessments and fixture bytes. This is a documentation verdict. The previous NOT READY report remains historical evidence.

The following short references identify source files throughout this report. Line numbers refer to the documents reviewed.

| Reference | Source and use |
|---|---|
| Prior audit | [6.27 independent re-audit](OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_INDEPENDENT_REAUDIT.md), especially lines 54–94 and 129–136. It preserves the earlier reviewer's account of the 41 original scenarios. |
| 6.26 | [Archive response and recovery corrections](OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_CORRECTIONS.md). The current file contains subsequent targeted edits. It cannot serve as a pristine earlier version. |
| Matrix | [6.28 targeted corrections](OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md), lines 13–18, 20–70, 74–140 and 142–190. |
| API and Data | [API specification](API_SPECIFICATION.md) and [Data model](DATA_MODEL.md). Relevant line numbers appear below. |
| Product and security | [Security design](SECURITY_DESIGN.md#authorization-and-database-permissions), [UX flows](UX_FLOWS.md#save-validation-and-concurrency-recovery), [Screen specifications](SCREEN_SPECIFICATIONS.md) and [Architecture](ARCHITECTURE.md). |
| Governance | [Repository instructions](../AGENTS.md), [implementation plan](IMPLEMENTATION_PLAN.md), [task breakdown](TASK_BREAKDOWN.md), [test strategy](TEST_STRATEGY.md#od-r3-and-od-r4-contract-verification), [release criteria](RELEASE_CRITERIA.md), [owner review package](OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md), [decisions required](OWNER_DECISIONS_REQUIRED.md), [open questions](OPEN_QUESTIONS.md) and [project status](PROJECT_STATUS.md). |
| Historical controls | [Original audit](OD_R3_OD_R4_CONTRACT_AUDIT.md), [remediation plan](OD_R3_OD_R4_REMEDIATION_PLAN.md), [15-finding checklist](OD_R3_OD_R4_FINAL_REAUDIT_CHECKLIST.md), [6.24 cases](OD_R3_OD_R4_CLOCK_READ_RECOVERY_FINAL_CORRECTIONS.md), [6.25 audit](OD_R3_OD_R4_CLOCK_READ_RECOVERY_FINAL_INDEPENDENT_REAUDIT.md) and [rejection fixture oracle](OD_R3_OD_R4_FINAL_TARGETED_CORRECTIONS.md#rejection-fixture-oracle). |

## Canonical copy route and gate order

The API, Data, Security, UX, screens, test strategy, release criteria and current 6.26 report identify one route, `POST /projects/{projectId}/copies`. The path ID is the owned source. The server takes its studio and a closed `Copy={operationId,name,studioSchemaVersion,derivationVersion,configuration,template}`, including a complete typed destination configuration and matching studio discriminator, exact target pins and explicit nullable template. It creates a distinct destination, version 1, with `201 {project,revision}`. A frozen typed draft can qualify independently of the source decoder. Neither the retained archive nor its digest establishes usable typed inputs. There is no revision selector or archive-only copy operation. See API 68–69, 156–160, 179, 201–212, 261–263 and Data 334–338, 363–367.

G1 hard ingress and G2 abuse controls precede G3 authentication, CSRF/Origin and source ownership. Missing/foreign source gives uniform project 404 even on replay. At G4 the server validates ID/deadline, locks and rechecks the receipt with trusted E. A matching live active receipt returns compact `200 {operationId,projectId,status:"ACTIVE"}`, a matching retired result gives 410, and a changed live digest gives 409 `OPERATION_ID_REUSED`. Replay bypasses new-work shape, decoder, counters and capacity. The source-independent owner operation GET can reconcile an earlier copy after source loss. With no live receipt, equality closes the immutable deadline. After admissible absence, recheck under writer locks. G5 applies only where the operation has an expected-state check. A new eligible copy with `configuration:null` fails G6 with one RFC 9457 `400 VALIDATION_FAILED` at `/configuration`. G7 rejects an unsupported submitted schema with `400 UNSUPPORTED_CONFIGURATION` at `/studioSchemaVersion`, or an otherwise admissible destination missing its required decoder with `503 CURRENT_DECODER_UNAVAILABLE`. All three precede G8 counters, G9 capacity and G10 business commit. No destination, head, revision, business receipt, pin, counter or generation side effect follows. See API 294–319, 409–422.

**Disposition.** The canonical route and G6/G7 distinction are resolved in the governing API. The 6.28 matrix does not supply an exact live-replay envelope in CPY-01. Its blanket default of “no matching receipt/intent” at line 74 also leaves successful and post-G4 COPY cases dependent on an unstated protocol mode. With the proposed handshake active they need a prepared intent. With the pre-proposal contract they must explicitly run under that contract. An exact replay of a successful null submission cannot be seeded as a normal V1 success because G6 forbids committing one. The reachable G4-before-G6 reuse example starts with a valid committed body and changes it to null.

## Historical decoder and archive verification

For both historical variants, R1 checks ownership, R2 pins the snapshot/retained membership and R3 verifies exact UTF-8 archive bytes, profile/envelope, SHA-256 fingerprint and common metadata/provenance, including independently checkable raw identity/pins. These checks precede semantic decoding. The archive-only reader cannot prove retired schema-specific relational values or geometry. For either GET, classify head status from its accepted snapshot. A current head missing its decoder yields 503 and a write/activation fence. See API 123–152, 217–245 and Data 326–342.

| Retained non-head condition | Exact wire obligations and limits |
|---|---|
| Advertised decoder unexpectedly unavailable/unloadable | HTTP 200 `HistoricalDecoderUnavailable`. Shared fields are studio, studioSchemaVersion, derivationVersion, template and configurationFingerprint. Required variant fields are configuration, resolvedReferences and derived (all null), compatibility with status and code both `HISTORICAL_DECODER_UNAVAILABLE`, canonicalProfile and retainedSnapshot. Historical revision GET adds revisionId, version and createdAt. R3 is a server precondition. The closed variant omits archiveVerification/metadataVerification. Record a private incident. Only a later read after restoration can produce typed data. |
| Recognized decoder intentionally retired | HTTP 200 `ArchiveOnly`. Same shared fields, null triplet, canonicalProfile and exact retainedSnapshot. Compatibility is `ARCHIVE_ONLY` / `SEMANTIC_INTERPRETATION_UNAVAILABLE`. Required archiveVerification has status VERIFIED, digest equal to configurationFingerprint and exact UTF-8 byte length. Required metadataVerification has status VERIFIED. Show the read-only explanation from UX 155. Neither response establishes semantic validity, editability, derivation, validation, preview, copy-from-archive or export. |
| Unrecognized stored schema, confirmed corruption, or temporary unreadability | Respectively 200 `SchemaUnavailable` after R3, generic 500 `INTERNAL_ERROR` with preservation and no archive, or 503 `SERVICE_UNAVAILABLE` before verification. A decoder that runs and throws or produces a divergent typed readback gives 500. On a write, fence and roll back tentative effects. Client failure requires communicated, conclusive noncommit proof for the entire intent. |

**Disposition.** ARC-03 and the API agree about the exact field set. Data 342 still says “only deliberate retained non-head archive fallback returns an archive variant.” If “deliberate” restricts decoder retirement, it excludes the unexpected decoder-loss branch. Name the three non-head conditions expressly or cross-reference API 235–239. The API wire definitions themselves are determinate.

## Identifiers, admission and reconciliation

| Identity | Scope, persistence and lifecycle |
|---|---|
| CREATE operationId | Client UUID keyed by owner and CREATE. No source/project path target in digest. The operation receipt and proposed recovery operation_id retain it. |
| COPY operationId | Client UUID keyed by owner and COPY. Canonical source target, body and immutable notAfter bind the digest. Different authorized source/body under the same live key conflicts. Source ID is outside the existing receipt, proposed recovery may retain content-free scope. Different kinds have separate keys. |
| SAVE requestId | Client UUID keyed by owner, normalized method and project route. Two save projects may use the same UUID independently. The save receipt and proposed recovery request_id retain it. Changed bound digest/deadline for an existing SAVE conflicts. |
| intentId | Server UUID and primary key for the proposed recovery record. POST reservation commits before body dispatch. Owner-only item lookup uses this locator. No generic mutationId or intentId substitution appears in the business body. Independent UUID generation does not itself guarantee unequal bit patterns across the two namespaces. |
| HTTP delivery and attempt | Server assigns a fresh X-Request-Id per delivery. The RFC 9457 traceId equals that delivery header. An accepted attempt has its own increasing number and server-computed request hash/encoding under the intent. These do not confer replay rights. |

An exact eligible delivery retains logical ID, owner, route, body and canonical UTC microsecond deadline. Receipt digest covers body excluding logical ID, notAfter, operation, target and encoding version. Exact committed replay creates no new attempt, revision or destination. OR-03 governs any same-ID retry. Unknown outcome prohibits a replacement ID. The proposed protocol uses PREPARED before dispatch, durable attempt admission before business work, COMMITTED atomically with business changes and the receipt, and separate durable rollback reconciliation after all writers/deliveries are fenced. PREPARED may close only at/after trusted cutoff with proof no admitted delivery can still commit. Preserve unresolved evidence. Terminal retention must outlast the corresponding receipt and admitted retry windows by an owner-selected interval. An active create/copy receipt has no expiry while its destination exists. Its 30-day retirement clock begins on destination deletion. A missing receipt/record, empty page, matching fingerprint, timeout, unavailable store or later rejection cannot establish a prior noncommit. Deleted or pruned results return at most owner-scoped metadata and never restore content. API 76–92, 298–327, 390. Data 138–155, 361–369, 407–414.

**Material contradictions requiring correction**

1. **Reservation replay.** API 80 gives 201 with exactly intentId, kind, PREPARED and notAfter, then 200 with the same reservation. Matrix MRC-02 requires requestId in that replay body. Decide the replay DTO and state when the reservation has since advanced. The correction names `POST /mutation-intents` (6.26 line 79, Matrix 58), but the API's endpoint section at 78–84 never declares that POST method/path. Put it beside the request variants and response in the API.
2. **Missing intent and competing outcomes.** MRC-03 requires “G1–G5 pass” while the expected rejection occurs at G4. API 80 promises 409 for missing/mismatched reservation. G4 at API 416 orders live receipt replay/mismatch/retirement and deadline checks but never locates the new handshake check among them. A valid live receipt predating the proposal is a concrete example where the omission matters. Set the order and pin the case preconditions. Also distinguish a closed deadline (409) from an open, too-distant deadline (400 under API 314–317) in the reservation wording “not eligible ... 409” at API 80.
3. **In-flight summary and result shape.** API 90 transitions the intent to IN_PROGRESS at acceptance. Data 144 assigns the intent summary OUTCOME_UNKNOWN when *any* attempt is in flight and none committed. Both answers fit a normal active writer. API 82 lists PREPARED and IN_PROGRESS on the wire, while API 92's item lookup outcome list omits both. Define the state returned by list/item for a healthy active writer, uncertain transaction and prepared-only reservation. The public `scope` field has no type or per-kind projection. Result nullability and project/revision states are enumerated, but no closed state/kind-to-result table specifies exactly which fields are populated, including for NOT_COMMITTED. Resolve the projection before testing full HTTP bodies. Security 81 requires minimum disclosure.
4. **Client proof and meaning of a retry.** CPY-07 mandates mutationOutcome on the immediate 500, while API 325 permits that extension only when proof exists and says it *may* be sent. Make the response mandatory for that scenario or seed its delivery as an explicit case condition. Preserve the distinction between conclusive rollback for an attempt and for the entire intent. Data 144's terminal noncommit and allowance for another OR-03 retry also need an explicit terminal-state/admission rule if such retries are ever selected.

## Recent filter and fresh-session recovery

API 82, Data 146, UX 145–148 and Screen 89 agree on required single `state` (invalid/missing/repeated gives 400 at `/state`). Unresolved returns all PREPARED, IN_PROGRESS and OUTCOME_UNKNOWN irrespective of age. Recent returns the same unresolved entries plus retained COMMITTED/NOT_COMMITTED entries with immutable reservation `createdAt >= E - R_recent`, including equality. E is the trusted non-regressing PostgreSQL watermark. The elapsed duration uses integer microseconds. Updates, retries and completion do not refresh createdAt. Separate evidence retention determines whether the item exists at all. There is no approved production horizon.

Clock distrust gives 503 for recent, with no partial page or application-clock substitute. Unresolved reads durable states without time classification. Invalid immutable timestamp gives 500 for the collection and preserves the row. Each page is live, ordered by (createdAt ASC, intentId ASC). Bind the integrity-protected cursor to owner, route/filter/horizon, sort, limit and last tuple. Subsequent pages use current E. Concurrent changes can alter membership. Foreign, malformed, expired or context-mismatched cursors give 400 at /cursor with restart guidance. Both recovery reads require authenticated owner predicates and no-store. Item absence/expiry/foreign lookup uniformly returns 404 OPERATION_NOT_FOUND. Owner switch clears prior user context. See API 82, 451–455 and Security 65, 81–84.

**Disposition.** The predicate itself is resolved as a proposal. FSR-01 still promises a committed SAVE on a “recent/unresolved” list. Unresolved must exclude it. Even recent must exclude a retained terminal outside the createdAt horizon. A long-running intent can disappear from both discovery views immediately after commitment. A known locator may still return COMMITTED. Without local state the user cannot necessarily recover that result. Specify the query, retained in-window fixture and operation-specific labels, and disclose the out-of-window discovery limit. This is a contract consequence independent of the numerical horizon OR-03/05 may select.

## Review of all 63 expanded acceptance cases

All rows are **unexecuted**. PASS means the text determines a consistent outcome for the stated observation, including applicable shared requirements in Matrix 74 and the governing sections. PARTIAL identifies a missing precondition, observable or branch. FAIL identifies an explicit contradiction. These statuses assess written expectations only. A PASS for one assertion does not settle the separate full recovery DTO or original-case coverage.

| Case | Documentation status | Source line and independent assessment |
|---|---|---|
| ARC-01 | PASS | Matrix 78. API 236, UX 155. Verified retired non-head returns 200 ArchiveOnly, matching digest and byte length. Read-only with no semantic controls. |
| ARC-02 | PASS | Matrix 79. API 235. Unsupported stored schema returns 200 SchemaUnavailable with its own code and null inputs. No substitute decoder. |
| ARC-03 | PASS | Matrix 80. API 140–142, 237. Unexpected non-head decoder loss gives 200, declared fields only and private incident. The two verification fields are absent. |
| ARC-04 | PASS | Matrix 81. API 238, 255. Missing retained archive produces 500 before decode. Preserve available evidence. |
| ARC-05 | PASS | Matrix 82. API 239, 250. On a head, missing decoder produces 503 CURRENT_DECODER_UNAVAILABLE. No archive success. |
| ARC-06 | PASS | Matrix 83. API 221–225. Historical GET explicitly requests derived data. Healthy derivation gives 200 Available for that same read-only revision. |
| ARC-07 | PASS | Matrix 84. API 231, 238. Digest mismatch produces 500. No decoder call, archive output or rewrite. |
| ARC-08 | PASS | Matrix 85. API 231, 238. Unusable archive profile produces 500 with no fallback profile or mutation. |
| ARC-09 | PASS | Matrix 86. API 231, 238. Invalid archived UTF-8/envelope produces 500 before decode. No raw bytes disclosed. |
| ARC-10 | PASS | Matrix 87. API 223–225. includeDerived=false bypasses derivation resources. 200 SavedInputsOnly with NOT_EVALUATED and null derived. |
| ARC-11 | PASS | Matrix 88. API 231, 238. Inconsistent common metadata/provenance produces 500. Preserve rows and suppress archive/decode. |
| CPY-01 | PARTIAL | Matrix 89. API 69, 311. First response is 201 and one version-1 destination. Replay “same result” lacks compact 200 fields. Specify contract mode or prepared intent. |
| CPY-02 | PASS | Matrix 90. API 227–241. Inspection alone yields 200 ArchiveOnly. With no POST there is no receipt, pin, counter or destination effect. |
| CPY-03 | PASS | Matrix 91. API 263, 418. Explicitly passes all preceding gates. New null configuration fails only G6 with 400 at /configuration, no business effects. |
| CPY-04 | PARTIAL | Matrix 92. API 207–212, 263. Separate typed frozen payload can create an independent destination. Clarify how absence of an intent under the matrix default passes admission. |
| CPY-05 | PARTIAL | Matrix 93. API 250, 419. G7 destination decoder failure gives 503 without business effects. Explicitly pass the proposed G4 reservation or select the earlier contract. |
| CPY-06 | PASS | Matrix 94. API 249, 419. Earlier gates explicitly pass. Unsupported submitted schema gets G7 400 at /studioSchemaVersion without effects. |
| CPY-07 | PARTIAL | Matrix 95. API 257, 325. Precommit mismatch and fenced rollback preserve prior state. A 500 with communicated proof supports Copy failed, but the wire extension is optional. Specify prepared admission and whether the proof is actually sent. |
| CPY-08 | PARTIAL | Matrix 96. API 82, 90, 257. Item 200 OUTCOME_UNKNOWN is one observation; the original POST is another. A retained accepted intent/locator is required despite the default. Name the separate request and its expected transport observation. |
| DR-01 | PASS | Matrix 97. API 250. Current GET with missing required decoder gives 503. Original head and bytes survive. |
| DR-02 | PASS | Matrix 98. API 250, Data 332. Decoder withdrawal during current GET yields 503, fence and verification before retry. Original destination-mutation coverage remains open below. |
| DR-03 | PASS | Matrix 99. API 254. Decoder present but throws on verified current input yields 500. Preserve head and fence affected tuple. |
| DR-04 | PASS | Matrix 100. API 245, 255. A required raw identity/pin failure yields 500 before decode. Preserve evidence. |
| DR-05 | PASS | Matrix 101. API 245, 254. Historical typed readback disagrees with verified archive. 500, no typed response, no repair write. |
| DR-06 | PASS | Matrix 102. API 236, 251. Deliberate retirement on recognized non-head gives 200 ArchiveOnly after R3. The current-head case is DR-01. |
| DR-07 | PASS | Matrix 103. API 221–225. Current typed GET with includeDerived=true and working dependencies gives 200 Available. No write or independent export promise. |
| DR-08 | PASS | Matrix 104. API 256. Temporary archive read timeout prevents verification and yields 503 SERVICE_UNAVAILABLE. No corruption classification. |
| MRC-01 | PARTIAL | Matrix 105. API 80. SAVE reservation gives 201 with four fields and no business change. The schema separates locator from client ID but has no cross-namespace UUID inequality invariant. |
| MRC-02 | FAIL | Matrix 106. API 80. Exact reservation replay gives 200. Matrix requires requestId while the original four-field “same reservation” response excludes it. |
| MRC-03 | FAIL | Matrix 107. API 80, 416–417. Setup passes G4 and G5, expectation fails G4. G4 leaves the location of MUTATION_INTENT_REQUIRED unspecified. |
| MRC-04 | PASS | Matrix 108. API 82, 90. Lost acknowledgement, live receipt and committed ledger allow owner item 200 COMMITTED. One revision and Saved. |
| MRC-05 | PASS | Matrix 109. API 82, 90. Retained terminal evidence after ordinary receipt expiry yields 200 COMMITTED. A current-head claim is forbidden. |
| MRC-06 | PASS | Matrix 110. API 90–92. Proven rollback, all deliveries fenced and durable finalization give item 200 NOT_COMMITTED. Only communicated proof allows Save failed. |
| MRC-07 | PASS | Matrix 111. API 90–92. Ambiguous commit with no conclusive receipt gives 200 OUTCOME_UNKNOWN. Keep ID, body and deadline. |
| MRC-08 | PASS | Matrix 112. API 80, 82, 90. After durable reservation and lost response, unresolved list returns PREPARED. Client withheld body. No negative inference. |
| MRC-09 | PASS | Matrix 113. API 82. Static unresolved fixture with distinct times gives 200 in ascending tuple order. For more than one page, “all” applies across traversal. |
| MRC-10 | PASS | Matrix 114. API 82. Known locator after evidence expiry gives 404 OPERATION_NOT_FOUND. No noncommit or new-ID retry. |
| MRC-11 | PASS | Matrix 115. API 82, Security 81. Another owner's locator gets the same 404 as absence. No owner metadata. |
| MRC-12 | PASS | Matrix 116. API 80. Existing SAVE reservation plus changed fixed deadline gives 409 IDEMPOTENCY_KEY_REUSED. No extra intent. |
| MRC-13 | PARTIAL | Matrix 117. API 80, 300. Changed authorized source with the same owner/COPY ID conflicts. Distinguish reservation POST (source in body) from business POST (source in path); the setup says existing intent, new source path and original digest without specifying which digest is already bound. |
| MRC-14 | PARTIAL | Matrix 118. API 80, 90. A changed body after binding gives 409. An existing PREPARED identity may still lack a bound first body. Specify an accepted prior body/digest or live receipt. |
| MRC-15 | PARTIAL | Matrix 119. API 80–82. Durable reservation with lost acknowledgement is discoverable as PREPARED and no body is sent. Kind is unspecified, so the exact triplet of kind, operationId and requestId is not fixed. Repeats MRC-08's committed branch. |
| MRC-16 | PASS | Matrix 120. API 82, 415. Store unavailable gives 503. No conclusion about the business transaction and no new mutation ID. |
| MRC-17 | PASS | Matrix 121. API 90, 306–315. No live receipt and E at/after deadline gives 409 MUTATION_WINDOW_CLOSED. Finalize the intent only after definitive admission fencing. |
| FSR-01 | FAIL | Matrix 122. API 82, UX 147–148. Unresolved cannot contain COMMITTED. Recent needs retained, in-window reservation time. Only SAVE is set up. Active CREATE/COPY fresh-session successes remain unmapped. |
| FSR-02 | PASS | Matrix 123. API 90, UX 135. Fenced and reconciled SAVE rollback gives owner item 200 NOT_COMMITTED and client Save failed. |
| FSR-03 | PARTIAL | Matrix 124. API 82, 90, Data 144. If transaction resolution is unknowable, return 200 OUTCOME_UNKNOWN. A merely active writer also satisfies “remains unresolved” and has conflicting summary rules. |
| FSR-04 | PARTIAL | Matrix 125. API 82, UX 145–148. Fresh owner may find PREPARED CREATE in either valid view without local state. A list requires explicit state, and public scope has no wire type. Specify Outcome unknown/Check status, no draft/body replay. |
| FSR-05 | PASS | Matrix 126. API 90, UX 148. Receipt expired plus retained committed SAVE record gives 200 COMMITTED. No assertion that its revision remains current. |
| FSR-06 | PASS | Matrix 127. API 82, UX 148. Both ordinary receipt and terminal record expired; known locator returns uniform 404. Keep Outcome unknown. |
| FSR-07 | PARTIAL | Matrix 128. API 82, 451–455. Tie-break order is defined for static rows. Specify state, page size and continuation sequence to assert exact pages. Owner-mismatched cursor should get 400 at /cursor. |
| FSR-08 | PARTIAL | Matrix 129. API 82, UX 148. Deleted destination remains historical 200 COMMITTED under the known locator. The row still says CREATE/COPY without two typed fixtures or exact revision/result nullability for either kind. |
| FSR-09 | PASS | Matrix 130. API 82, Security 81–84. On owner switch, collection excludes the prior entry and direct item lookup gives uniform 404. Clear prior user context. |
| FSR-10 | PASS | Matrix 131. API 90–92. Expired SAVE receipt plus fenced rollback in retained ledger gives 200 NOT_COMMITTED and confirmed Save failed. |
| FSR-11 | PASS | Matrix 132. API 415, UX 148. Recovery store unavailable gives 503. Status can be checked later; no write retry or terminal claim. |
| FSR-12 | PASS | Matrix 133. API 82, UX 148. Committed SAVE with active project and pruned revision gives 200 COMMITTED with ACTIVE/PRUNED. No revision restoration. |
| FLT-01 | PASS | Matrix 134. API 82. Retained terminal at E minus test horizon is included. Equality tests the inclusive predicate. |
| FLT-02 | PASS | Matrix 135. API 82, Data 146. One microsecond before cutoff is excluded, with evidence retained independently. |
| FLT-03 | PASS | Matrix 136. API 82. One microsecond after cutoff is included for the owner. No mutation. |
| FLT-04 | PASS | Matrix 137. API 82. Distrusted E makes recent return 503. No partial data, expiry decision or local-clock substitution. |
| FLT-05 | PASS | Matrix 138. API 82. Unresolved view uses durable state regardless of age or clock trust. Parameterize the three unresolved states with identical membership. |
| FLT-06 | PASS | Matrix 139. API 82, Data 146. Invalid immutable timestamp fails the entire owner list with 500 and preserves the record. Both views must enforce it. |
| FLT-07 | PARTIAL | Matrix 140. API 82, 155, 451–455. For limit 1, tie-break by intentId. Specify required filter, eligible state/time of both rows, first cursor and terminal nextCursor value; “valid nextCursor” alone does not distinguish the pages. |

Inventory: ARC 11, CPY 8, DR 8, MRC 17, FSR 12, FLT 7. Total 63 distinct IDs. **46 PASS, 14 PARTIAL, 3 FAIL** for documentation quality.

## Traceability of the 41 original 6.26 cases

Each first column corresponds to one original case independently identified in the prior audit. The second column reproduces the mapping claimed in Matrix 148–188 (by case ID). The last column checks whether those exact references carry the original conditions forward. The earlier audit documents several combinations since removed from the edited 6.26 table. An unchanged ID alone does not preserve those branches.

| Original | Claimed 6.28 targets | Independent coverage judgment |
|---|---|---|
| ARC-01 | ARC-01 | Prior audit 54. Preserved. Verified retired semantics and UI limits. |
| ARC-02 | ARC-02 | Prior audit 55. Preserved. Unsupported stored schema. |
| ARC-03 | ARC-03 | Prior audit 56. Corrected. Unexpected decoder loss retains R3 guarantee without undeclared fields. |
| ARC-04 | ARC-04, ARC-07, ARC-08, ARC-09, ARC-11 | Prior audit 57. Substantially preserved. Bytes, digest, profile, encoding and mismatched provenance are split. Missing common metadata is a distinct setup still implicit in API 238. |
| ARC-05 | ARC-05 | Prior audit 58. Preserved. Missing current decoder. |
| ARC-06 | ARC-06, ARC-10 | Prior audit 59. Preserved. Explicit true/false includeDerived selects the historical result. |
| CPY-01 | CPY-01 | Prior audit 60. Partial. First write is exact. Replay requires the compact response and admission mode. |
| CPY-02 | CPY-02 | Prior audit 61. Preserved. Inspect archive without a mutation. |
| CPY-03 | CPY-03 | Prior audit 62. Preserved. New eligible null copy fails G6. |
| CPY-04 | CPY-04 | Prior audit 63. Partial. Independent frozen payload retained. Qualify prepared admission. |
| CPY-05 | CPY-05 | Prior audit 64. Partial. Correct destination 503, with the same admission qualification. |
| CPY-06 | CPY-06 | Prior audit 65. Preserved. Unsupported destination schema gets G7 400. |
| CPY-07 | CPY-07, CPY-08 | Prior audit 66. Partial. Fenced rollback and uncertain commit split. Fix optional proof and distinguish POST from subsequent lookup. |
| DR-01 | DR-01 | Prior audit 67. Preserved. Current-head unavailability. |
| DR-02 | DR-02 | Prior audit 68. Incomplete. Only a GET loses its decoder after preflight. Neither this mapping nor CPY-05's early rejection covers a destination losing its decoder after preflight. Distinguish confirmed rollback, previously committed result and unresolved mutation evidence. |
| DR-03 | DR-03 | Prior audit 69. Incomplete map. Only decoder execution failure maps here. CPY-06 and DR-06 respectively describe unsupported submitted schema and historical retirement; add those explicit links and distinguish owner actions/fences. |
| DR-04 | DR-04 | Prior audit 70. Preserved for raw relation integrity before decoding. ARC-04/07/08/09/11 supply complementary archive faults. |
| DR-05 | DR-05 | Prior audit 71. Partial. Historical read is clear. If retaining original mutation mismatch branch, map CPY-07/08 explicitly with transaction evidence. |
| DR-06 | DR-06 | Prior audit 72. Partial map. Retired non-head result is explicit. DR-01 or ARC-05 supplies the original paired current-head 503. |
| DR-07 | DR-07 | Prior audit 73. Partial map. Only current derived success here. ARC-06/10 supply two historical flag outcomes. Record an exact saved-input-only current read if both current-read outcomes are claimed. |
| DR-08 | DR-08 | Prior audit 74. Preserved. Transient storage fault. |
| MRC-01 | MRC-01 | Prior audit 75. Partial. Four-field reservation represented. Distinct namespaces do not imply unequal UUID values. |
| MRC-02 | MRC-02, MRC-12, MRC-13, MRC-14 | Prior audit 76. Partial. Covers exact SAVE reservation with conflicting response shape, SAVE deadline, COPY source and changed SAVE body. Distinguish under-specified request stages. No exact changed CREATE/COPY deadline replay case if claiming per-kind coverage. |
| MRC-03 | MRC-03 | Prior audit 77. Contradictory gate setup prevents executing the original missing-reservation rejection as written. |
| MRC-04 | MRC-04 | Prior audit 78. Preserved. Lost acknowledgement with a live receipt. |
| MRC-05 | MRC-05 | Prior audit 79. Preserved. Retained commit evidence after receipt expiry. |
| MRC-06 | MRC-06 | Prior audit 80. Preserved. Authoritative fenced rollback. |
| MRC-07 | MRC-07 | Prior audit 81. Preserved. Unknown commit with missing receipt. |
| MRC-08 | MRC-08, MRC-15 | Prior audit 82. Incomplete. Both assume the reservation committed before loss. Neither describes uncertain reservation commit or the no-visible-record branch. Withhold the business body and distinguish what empty list/lookup can establish. |
| MRC-09 | MRC-09 | Prior audit 83. Partial map. Distinct-time ascending order is covered. FSR-07 and FLT-01–07 are needed for tie, cursor and filter assertions. |
| MRC-10 | MRC-10, MRC-16 | Prior audit 84. Preserved. Expired/absent record (404) and unavailable store (503) have separate conditions. |
| MRC-11 | MRC-11 | Prior audit 85. Preserved. Foreign locator masking. |
| FSR-01 | FSR-01 | Prior audit 86. Incomplete. Only SAVE remains and its list oracle is wrong. The prior audit records active SAVE, CREATE and COPY with different success labels and original result identities. |
| FSR-02 | FSR-02 | Prior audit 87. Preserved. Rollback proved to client in fresh session. |
| FSR-03 | FSR-03 | Prior audit 88. Partial. Status check only is retained, but in-flight and uncertain summary rules compete. |
| FSR-04 | FSR-04 | Prior audit 89. Partial. Prepared CREATE discovered without local storage. Public scope projection and distinct PREPARED/IN_PROGRESS evidence remain incomplete. |
| FSR-05 | FSR-05, FSR-10 | Prior audit 90. Preserved. Terminal proof of commit and noncommit after receipt expiry are split. |
| FSR-06 | FSR-06, FSR-11 | Prior audit 91. Partial. Absent and unavailable cases are split. A readable but untrustworthy record is not necessarily either; specify response and preserve unknown. |
| FSR-07 | FSR-07 | Prior audit 92. Partial. Static ties/multiple unresolved records represented. FLT-07 adds a page boundary, but still needs exact request/continuations. No UI evidence for keyboard-operable status actions in this mapping (6.26 line 145). |
| FSR-08 | FSR-08, FSR-12 | Prior audit 93. Partial. Deletion and pruning split. Deleted CREATE/COPY still groups two kinds with incomplete result shape. |
| FSR-09 | FSR-09 | Prior audit 94. Preserved. Owner switch masks foreign list/item. |

All 41 distinct source IDs map to existing entries in the formal trace table. The seven FLT cases supplement filter coverage. Separately, the finding-disposition table at Matrix 13–17 cites **CPY-09**, **DR-10** and **CASE-TRACE-01 through CASE-TRACE-05**. None exists in the 63-row registry. That table also cites FSR-01 for the copy route although the case sets up SAVE. Correct the references and scope claims without treating those names as executed checks.

## Cross-document regressions across the 15 original findings

These dispositions compare current documentation with the [original audit](OD_R3_OD_R4_CONTRACT_AUDIT.md#findings) and [re-audit checklist](OD_R3_OD_R4_FINAL_REAUDIT_CHECKLIST.md). “Preserved” addresses the documented rule only.

| Finding | Disposition and evidence | Remaining gate |
|---|---|---|
| H1 · Receipt expiry, uniqueness and races | Existing full-key reservation, live/expired boundary and atomic business/receipt outcome are preserved (Data 407–414). Proposed handshake has no published priority against existing receipts. | Specify admission order, OR-03 TTL/horizon/retry and PostgreSQL race/cleanup evidence. |
| H2 · Deleted copy source | Preserved. Source-gated POST sees project 404. Owner operation GET independently returns active/retired results or uniform 404 (API 294, 308–319). Ordinary receipt contains no source (Data 148–155). | OR-01/03 recovery policy and owner-isolation/deletion interleaving tests. |
| H3 · Version/resource transitions | Preserved. API 181–212 and Data 334–344 require exact submitted target, provenance, pins and editable destination decoder. Frozen draft may remain copyable independently of source derivation. | OR-02/07 admissible tuples, transition decisions and future round-trip tests. |
| H4 · Snapshot reads during cleanup | Preserved. Data 365, 369 and API 217–227 require owner-scoped repeatable read, retained membership at acceptance and no current-head age pruning. | PostgreSQL owner-read/delete/prune and export/save interleavings. |
| H5 · Legacy migration | Preserved. Data 416–429 retains owner/project preflight, no guessed inputs, writer fencing and fail-closed disposition. | OR-06 is conditional on failed preflight; authorized migration and recovery evidence. |
| H6 · Raw bytes and fixtures | Preserved at file level. Corpus and 17 rejection mappings remain documented, with exact digests below. | OR-04 profile approval, production decoder/canonicalizer, rejection behavior and storage round-trip tests. |
| H7 · Bounded studio activation | Preserved as a gate. API 459 onward, implementation plan and release criteria require tested scope, exact limits and production workload evidence. | OR-07, Paper/Book/Brick technical feasibility, user validation and measured limits. |
| M1 · Wire shapes/routes | Partially resolved. Canonical copy and archive wire arms are clear (API 69, 123–160). Reservation POST declaration, replay DTO and public recovery scope/result projections remain incomplete (API 80–82). | Correct wire contract and exact per-kind oracles. |
| M2 · Error and availability precedence | Partially resolved. G6/G7 are now distinct (API 418–419). MRC-03 contradicts G4, and CPY-07 mandates a discretionary extension (API 325, 416). | Specify exact ordering and separate proof received by client from server knowledge. |
| M3 · Relational overlap and constraints | Existing wire-storage mapping and constraint rules preserved (Data 295–324). Proposed logical attempt/summary semantics conflict (Data 142–144 versus API 90). | Resolve state projection before schema review. No DDL or privileged-write verification here. |
| M4 · Numeric coercion and ordering | Preserved. API 443–449, Data 322–324 and canonical profile retain token grammar, scalar ordering and bounds before coercion. Cursor/clock microseconds introduce no alternate numeric encoding. | OR-04 and implementation tests including rejection pointers and counter exhaustion. |
| M5 · Cursor/privacy | Partially resolved. Required filter, inclusive cutoff, owner predicate, no-store and live keyset binding are documented (API 82, 451–455). FSR-01 and FLT-07 still lack a valid exact membership/page oracle. | OR-05 pagination choices, OR-03 horizon and owner/cursor/cache tests. |
| L1 · Trace versus mutation ID | Resolved at design level. Server header/trace correlation changes per delivery. Business ID, intent locator and accepted attempt stay distinct (API 390, Data 142). | Future retry/replay trace verification; fix unsupported UUID inequality in MRC-01. |
| L2 · Exact retention | Existing 365 × 24-hour non-head expiry, 100-revision cap and 30 × 24-hour retired-operation interval preserved (Data 152–155, 369). New recent view is a filter on creation time and differs from terminal evidence TTL. | OR-03 and OR-05 must select policy and limits. Preserve separate interval and approved deletion boundary. |
| L3 · Planning/schema authority | Governance boundary preserved. Test strategy 75 and release criteria 58 reference the matrix as unexecuted. Project status 11 describes correction work but cannot establish that all problems were resolved. | Correct source and matrix discrepancies before any detailed owner review. Prior scaffold evidence does not satisfy these gates. |

## Disposition of the five inherited 6.25 issues

| Finding | 6.29 disposition |
|---|---|
| DEC-07 | ArchiveOnly and HistoricalDecoderUnavailable have distinct, closed wire arms. API and ARC-03 agree on implicit verification for the incident branch. Clarify Data 342's “only deliberate” wording. |
| DEC-13 | Source route, G6 null root, G7 unsupported schema and G7 destination decoder loss are resolved in API 249–263. Copy case defaults still need a valid route-admission context. |
| DEC-14 | Read corruption, decoder disappearance and temporary failures have distinct API outcomes. The late destination branch and client-visible rollback proof remain incomplete in the 41-case migration. |
| REC-01 | Proposed retained evidence can establish a committed SAVE after receipt expiry. Missing evidence cannot prove failure. Reservation replay, active-attempt state, noncommit proof/retry and precedence prevent closure. |
| REC-08 | Conditional owner-only fresh-session listing and account isolation are documented. The terminal filter oracle, out-of-window discovery guarantee, per-kind coverage and public projection prevent closure. |

## Owner decisions and authority

The [owner response sheet](OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md) lines 17–30 agrees with [decisions required](OWNER_DECISIONS_REQUIRED.md), [open questions](OPEN_QUESTIONS.md) and [project status](PROJECT_STATUS.md). OD-R3/OD-R4 direction is approved with edits. Detailed acceptance is pending.

| Decision | Recorded state | Outstanding decision or evidence |
|---|---|---|
| OR-01 | Pending | Owner discovery, recovery scope, copy flow and UI wording. |
| OR-02 | Pending | Submitted copy pins, transitions and any draft lease. |
| OR-03 | Pending | Trusted clock, deadline cap, save TTL, retry policy, terminal evidence retention and relation to finite recent horizon. |
| OR-04 | Pending | Canonical byte profile and fixture approval. |
| OR-05 | Pending | Search, recovery filters, live cursor policy/lifetime, key custody and page limits with OR-07. |
| OR-06 | Conditional | Owner disposition only for unrecoverable legacy data found in preflight. |
| OR-07 | Pending evidence | Studio/domain inputs, technical feasibility and shared workload limits. |
| OR-08 | Pending | Detailed contract approval has not started and is unauthorized. |
| OR-09 | Not authorized | Separate Phase 7 readiness and authorization. |

The proposed API, logical ledger, attempts, fresh-session queue, finite terminal retention and R_recent need approval and subsequent implementation. Before activation, a user lacking authoritative original-intent evidence stays at **Outcome unknown** and cannot retry with a new identity. No published numeric R_recent, cursor TTL or save TTL follows from this review.

## Preservation and evidence limits

I computed SHA-256 over the local file bytes with PowerShell Get-FileHash and compared each value with the prior audit and the Matrix preservation section. All three matched.

| File | Actual SHA-256, equal to recorded baseline | Inventory inspected |
|---|---|---|
| [6.24 clock/read/recovery cases](OD_R3_OD_R4_CLOCK_READ_RECOVERY_FINAL_CORRECTIONS.md) | `04BDF79C6AF9B46E650BA61B7B7945239CED7C6A6512A8541B7CDCCB515FF6A9` | 31 rows. WMR-01–09, DEC-01–14 and REC-01–08. |
| [Envelope vectors](CONFIGURATION_FINGERPRINT_VECTORS.json) | `52BE1DABAF3D168384017341C74AB2E137AC34F8286E70788623B98E0E4B7565` | 29 positive envelope fixtures. |
| [Raw input vectors](CONFIGURATION_FINGERPRINT_INPUT_VECTORS.json) | `27BCB85FA5EE4678E92951DF44B3E74BE150DECEA47DA502CCE18EAEB1997775` | 8 HTTP-200 and 1 codec-only positives. 16 HTTP-400 and 1 HTTP-409 rejection definitions. |

All 17 rejected raw fixture IDs occur exactly once in the historical rejection oracle at lines 48–64. Each fixture’s expected field pointer matches its oracle row, including the empty root pointer. The 38 positive fixtures and 17 rejection mappings are preserved as definitions. All 31 earlier cases and 63 expanded cases remain unexecuted. A matching file hash establishes byte preservation only. It does not establish product canonicalization, SQL consistency, decoder behavior, browser recovery or rejection behavior. This reviewer created only this report. Source documents, fixtures, acceptance cases, implementation, infrastructure, owner records and Git were left untouched. No application, database, browser, Playwright or feasibility tests ran.

## Required follow-up

Correct the reservation wire response, missing-intent gate placement, attempt/summary lifecycle and recovery result projection in the governing API and Data documents. Fix terminal discovery and the case conditions before updating their mappings. Validate all cited IDs against the 63-row registry and compare each split with the original reviewer descriptions. Request another independent documentation review of those corrections.

Owner policy decisions, production canonicalizer and persistence verification, Paper → Book → Brick feasibility, cross-studio user validation, visual-reference approval, workload evidence, capacity-based re-estimation and a separate Phase 7 decision remain outstanding. **OR-08 must not begin. Phase 7 / Milestone 7 remains NOT READY and unauthorized.**
