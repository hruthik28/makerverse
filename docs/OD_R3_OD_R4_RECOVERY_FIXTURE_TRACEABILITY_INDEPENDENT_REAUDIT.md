# OD-R3 / OD-R4 Recovery Fixture and Traceability Independent Re-audit

**Verdict: NOT READY FOR OWNER REVIEW**

## Independence, scope, and evidence boundary

Reviewer: a newly assigned independent audit agent in this session. The reviewer did not author Milestones 6.26, 6.28, 6.30, 6.32, or 6.34 and did not make their substantive contract edits. The repository has no Git commit history, so authorship outside this session cannot be independently authenticated from Git history; independence is established by task assignment and session history, with that limitation disclosed.

The audit inspected the current fixture catalogue, Milestone 6.34 correction report, 92-case matrix and trace table, API and data model recovery clauses, security, UX, screen, test, release, owner-review, decision/open-question/status records, and preserved Milestone 6.31 / 6.33 audit reports. Governing locations are cited by path and heading. Read-only structural enumeration and SHA-256 comparisons were performed. No application, database, browser, implementation, rejection, or feasibility tests were run. Acceptance cases remain documentation-defined; no production recovery API or canonicalizer is verified.

## Executive assessment

Milestone 6.34 materially improves the package: the matrix has 92 unique IDs, every case has a fixture link, FLT-09 has a stated live-page scenario, CPY-01 distinguishes the pre-intent baseline, CPY-04 rejects while OR-02 is pending, and the trace table separates primary from supporting cases. The governing API and data model declare a canonical recovery union and separate intent and attempt states.

Three material defects remain:

1. **FLT-09's exact cursor is not a reproducible valid cursor.** The fixture literal eyJmaXh0dXJlIjoiRkxULTA5LUJ9 decodes to {"fixture":"FLT-09-B"}. The API requires a cursor bound to owner, route, filter, R_recent, limit, and last tuple (API_SPECIFICATION.md, Proposed owner mutation recovery; Pagination). The catalogue supplies neither a valid signed/test-key cursor nor a deterministic cursor-construction rule. The case's exact-token expectation therefore cannot be reconciled with the governing cursor contract.
2. **Full recovery DTO expectations are not fully fixture-backed.** The common per-case fixture table has createdAt, notAfter, and intent stateChangedAt, but not per-attempt startedAt and attempt stateChangedAt; the API requires both in every non-null latestAttempt (API_SPECIFICATION.md, Proposed owner mutation recovery; RECOVERY_ACCEPTANCE_FIXTURES.md, Per-case fixture literals and Common DTO expansion defaults). Cases promising exact full DTOs for admitted attempts frequently refer to fixture timestamps without providing them. Several list cases assert exact row membership with only one case-local fixture row rather than a complete multi-row dataset.
3. **CPY-04 is not a complete primary replacement for the original copy scenario.** Current CPY-04 tests the pre-approval 409. CPY-10 alone covers the original successful archive-only-source copy with a separately supplied typed payload, but is explicitly hypothetical and gated on OR-02 approval, which remains Pending. The trace row still calls CPY-04 the primary replacement and CPY-10 merely supporting (OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md, Traceability from all 41 original cases). The original successful branch is therefore not currently covered by an approved acceptance path.

An additional test-data defect contributes to the DTO finding: OR02_APPROVAL_CPY10 is only a UUID alias; the catalogue does not define an approval-record shape, exact scope payload, or assertion proving that the test-only policy gate consumed that record. The case says the fixture records scoped approval, but that record cannot be reconstructed from the fixture entry.

## Case assessment summary

| Result | Count |
|---|---:|
| PASS | 28 |
| PARTIAL | 63 |
| FAIL | 1 |
| **Total** | **92** |

PASS means the documented scenario has a singular, contract-consistent expected outcome and enough fixture inputs for that outcome. PARTIAL means the broad branch agrees with the contract, but exact fixture values, DTO fields, conditional approval, or test setup are insufficient. FAIL means the specified exact expectation conflicts with or cannot satisfy a normative requirement.

## Individual assessment of all 92 cases

“Attempt fixture gap” means per-case fixtures omit required latestAttempt.startedAt and latestAttempt.stateChangedAt. “Archive fixture gap” means the FX row does not provide exact retained archive bytes/text, expected digest/length, or exact stored metadata state. “Complete DTO gap” means a case asks for a full recovery item but leaves required values implicit.

| Case | Result | Independent evidence / defect |
|---|---|---|
| ARC-01 | PARTIAL | API ArchiveOnly shape is declared, but FX-ARC-01 does not provide exact retained bytes/profile metadata needed to assert retained snapshot, digest and UTF-8 length. |
| ARC-02 | PARTIAL | Status/code branch matches API; fixture does not give the exact unsupported stored schema token and archive/common metadata values. |
| ARC-03 | PARTIAL | Correctly excludes undeclared verification fields, but exact HistoricalDecoderUnavailable response values and retained archive input are not fixture-defined. |
| ARC-04 | PARTIAL | Missing archive → 500 agrees with API; fixture does not identify the exact missing archive/revision record setup. |
| ARC-05 | PARTIAL | Current-head decoder loss → 503 agrees with API; exact project/head/revision fixture state is absent. |
| ARC-06 | PARTIAL | Historical typed read is valid, but exact revision, schema, and full Available response data are not specified. |
| ARC-07 | PARTIAL | Digest mismatch → 500 is correct; no exact archive bytes and mismatching stored digest are supplied. |
| ARC-08 | PARTIAL | Profile failure → 500 is correct; unsupported/corrupt profile literal and retained object are unspecified. |
| ARC-09 | PARTIAL | Encoding failure → 500 is correct; malformed UTF-8 bytes/envelope are not literal fixture values. |
| ARC-10 | PARTIAL | SavedInputsOnly / NOT_EVALUATED behavior agrees with API; exact historical typed payload and resource identity are not provided. |
| ARC-11 | PARTIAL | Metadata mismatch → 500 agrees with API; neither side of the expected provenance comparison is fixture-defined. |
| CPY-01 | PARTIAL | Current pre-intent path and 201 envelope are clear, but row embeds an additional lost-ack/reconciliation branch without specifying its separate operation-GET response or exact recovery evidence. |
| CPY-02 | PARTIAL | No-copy inspection behavior is consistent; returned ArchiveOnly payload and exact source revision are unspecified. |
| CPY-03 | PARTIAL | G6/null configuration result is exact; follow-up full item needs attempt timestamps not supplied by FX-CPY-03. |
| CPY-04 | PASS | Given OR-02 Pending, authorized source, no matching live receipt and new work, API explicitly rejects with 409 STUDIO_OPERATION_UNAVAILABLE before intent/receipt/business effects. It does not test the original approved-copy branch. |
| CPY-05 | PARTIAL | G7 decoder response is defined, but follow-up CLOSED_NOT_COMMITTED item lacks exact admitted-attempt timestamps and full values. |
| CPY-06 | PARTIAL | G7 unsupported submitted schema response is clear; exact full follow-up recovery DTO and attempt timestamps are not in the fixture. |
| CPY-07 | PARTIAL | Confirmed rollback behavior is coherent; full item has no exact attempt timestamp fixture and the response proof extension remains dependent on authoritative evidence. |
| CPY-08 | PARTIAL | Unknown outcome state is correct, but exact intent/attempt timestamps and trigger establishing no authoritative response are not represented by FX-CPY-08. |
| CPY-09 | PASS | Existing live copy receipt exact replay is a singular 200/no-duplicate outcome; API and data model define source-owner check and compact receipt replay. |
| CPY-10 | PARTIAL | Hypothetical behavior is clearly not actual approval, but the approval alias is only a UUID, not a fixture record with exact OR-02 approval scope; it cannot instantiate the stated gate. |
| DR-01 | PARTIAL | Current-head decoder absence → 503 matches API; current head and decoder tuple lack exact fixture identity. |
| DR-02 | PARTIAL | Withdrawal before decode → 503/fence is consistent; exact timing/decoder availability evidence is not specified. |
| DR-03 | PARTIAL | Decoder exception on verified data → 500 is consistent; exact input/schema/error injection setup is absent. |
| DR-04 | PARTIAL | Raw identity/pin failure → 500 is consistent; exact missing/inconsistent row and referenced owner/revision are not fixed. |
| DR-05 | PARTIAL | Readback mismatch → 500 is consistent; expected typed and archived values are not given. |
| DR-06 | PARTIAL | Retired non-head decoder → ArchiveOnly is consistent; exact archive fixture data is missing. |
| DR-07 | PARTIAL | Healthy derived read → Available agrees with API; exact revision and output DTO values are not supplied. |
| DR-08 | PARTIAL | Transient archive access → 503 is consistent; no fixture identifies the timeout/fault point or exact requested revision. |
| DR-09 | PARTIAL | Destination decoder disappearance + confirmed rollback maps to 503 and closed intent, but full DTO attempt timestamps are missing. |
| DR-10 | PARTIAL | Unknown copy commit is correct; exact same-identity recovery projection lacks attempt timestamps. |
| DR-11 | PARTIAL | G7 unsupported schema → 400 is consistent; required full follow-up DTO has no exact attempt times. |
| DR-12 | PARTIAL | Current decoder failure → 500/fence is consistent; exact stored input and fault trigger are absent. |
| DR-13 | PARTIAL | Typed saved-input-only response is correct; exact current head/schema/resource fixture values are not supplied. |
| MRC-01 | PASS | Reservation creation has exact SAVE ID, scope, status, kind and no-business-effect expectation; API declares reservation shape and persistence boundary. |
| MRC-02 | PASS | Exact reservation replay is a distinct 200 immutable body with requestId; per-delivery correlation is explicitly separate. |
| MRC-03 | PASS | G1–G3 pass, G4 rejects missing prepared intent with 409 MUTATION_INTENT_REQUIRED; G5–G10 and business side effects are explicitly excluded. |
| MRC-04 | PARTIAL | Committed lost-ack branch is right, but complete committed DTO/result and attempt timestamps are not enumerated in this row/fixture. |
| MRC-05 | PARTIAL | Receipt-expired item lookup branch is right; full committed result and attempt timestamps are left implicit. |
| MRC-06 | PARTIAL | Authoritative rollback and owner-visible closed state are right; exact attempt timestamps and full DTO projection are missing. |
| MRC-07 | PARTIAL | Outcome remains unknown, but exact latest-attempt times and proof that no active worker remains are not fixture values. |
| MRC-08 | PARTIAL | PREPARED discovery after reservation ack loss is coherent; exact full recovery DTO and request/receipt persistence evidence need more than “exact identity.” |
| MRC-09 | PARTIAL | Three-row list has no three exact row definitions in FX-MRC-09; “fixture-bound” rows/timestamps do not yield deterministic membership/order or full DTOs. |
| MRC-10 | PASS | Known expired locator returns uniform 404 and explicitly does not imply noncommit. |
| MRC-11 | PASS | FX-MRC-11 uses actor OWNER_B/record owner OWNER_A; uniform 404 and no owner data leak match API/security. |
| MRC-12 | PASS | Same SAVE key with D1 vs D2 has exact 409 key-reuse conflict and no new reservation. |
| MRC-13 | PASS | Same COPY operation identity with source SRC_A vs SRC_B is correctly a key-reuse conflict; both sources are stated owned, so no ownership masking branch is mixed in. |
| MRC-14 | PASS | Exact changed SAVE body is given in the catalogue and the live receipt/key conflict precedes G6/G7 under API rules. |
| MRC-15 | PARTIAL | CREATE reservation identity is fixed and body withheld; PREPARED response still lacks exact createdAt and full DTO member values in the case assertion. |
| MRC-16 | PASS | Unavailable recovery store has one exact 503 result and no noncommit inference/new retry. |
| MRC-17 | PASS | Trusted E at/after immutable deadline, no live receipt, and no accepted attempt yields 409 plus stated PREPARED closure result; side effects are excluded. |
| MRC-18 | PARTIAL | IN_PROGRESS is properly distinguished from unknown; FX does not supply the asserted live-worker lease/evidence or attempt timestamps. |
| MRC-19 | PARTIAL | OUTCOME_UNKNOWN branch is appropriate; no exact attempt timestamps or immutable recovery evidence fixture. |
| MRC-20 | PASS | Reservation replay after advancement returns the same immutable reservation; separate item GET observes state. This matches API definition. |
| MRC-21 | PASS | Concurrent exact reservation has unique-key serialization and one 201/one 200 with same reservation body, per API rule. |
| MRC-22 | PASS | CREATE deadline reuse conflict has precise key and response. |
| MRC-23 | PASS | Legacy live receipt replay before proposed intent requirement matches the explicit API rollout boundary. |
| MRC-24 | PARTIAL | Receipt expiry does not erase retained item; full SaveResult IDs, timestamp and attempt fields are not specified. |
| MRC-25 | PASS | Reservation acknowledgment loss, same-key replay and no business body are a deterministic scenario. |
| MRC-26 | PASS | COPY deadline mismatch under same identity returns 409 and preserves the original reservation. |
| MRC-27 | PARTIAL | Hypothetical OR-03 retry is clearly not current policy, and attempt 2 time is explicit; but no exact approval-record fixture exists and full prior attempt evidence/transition timestamps are not represented by the common fixture. |
| MRC-28 | PARTIAL | Concurrency outcome is stated, but the same missing retry-approval fixture and full attempt history prevent an independently reconstructible exact DTO/authorization gate. |
| MRC-29 | PARTIAL | Replay response is named but its project/version/revision/receipt-expiry values are not supplied; full item still lacks exact attempt time. |
| MRC-30 | PARTIAL | Correctly sends lookup only and preserves unknown; exact attempt timestamps and full union response values are not supplied. |
| MRC-31 | PARTIAL | Closed-intent behavior after receipt expiry is correct; full item data and exact transition/result values remain implicit. |
| FSR-01 | PARTIAL | Correctly uses recent for committed terminal results, but depends on pending R_recent and does not supply complete Save item / attempt values. |
| FSR-02 | PARTIAL | Confirmed noncommit response is correct; complete DTO values and attempt timestamps are not concretely fixture-bound. |
| FSR-03 | PARTIAL | Unknown state is correct; exact attempt data and recovery evidence are missing. |
| FSR-04 | PASS | PREPARED CREATE discovery has a singular list response and exact zero-attempt/null fields; no mutation body is resent. |
| FSR-05 | PARTIAL | Receipt-expired commit retrieval is correct; exact committed result/attempt projection is omitted. |
| FSR-06 | PASS | Both receipt and record expired, known locator → uniform 404, with explicit no-retry/no-noncommit inference. |
| FSR-07 | PARTIAL | Three-row static traversal lacks exact three item IDs and timestamp values in FX-FSR-07, so exact page membership cannot be independently reconstructed. |
| FSR-08 | PARTIAL | Deleted CREATE result state is correct but its project/revision result values and mutation identity are incomplete. |
| FSR-09 | PASS | FX-FSR-09 request/record owners differ and the list/item masking outcome is singular. |
| FSR-10 | PARTIAL | Retained proof after receipt expiry is correct, but complete item attempt fields are absent. |
| FSR-11 | PASS | Store outage has exact 503 and leaves user at unknown/no mutation retry. |
| FSR-12 | PARTIAL | ACTIVE/PRUNED committed result statuses are named, but complete IDs, commit timestamp and attempt projection are not exact. |
| FSR-13 | PARTIAL | Correct recent list branch, but test depends on pending production horizon and does not include complete Create item values. |
| FSR-14 | PARTIAL | Correct recent list branch, but pending horizon and incomplete Copy result projection prevent a complete oracle. |
| FSR-15 | PARTIAL | The case asserts exact active attempt timestamp values, but the referenced fixture row does not actually contain those attempt times or a live worker lease. |
| FSR-16 | PARTIAL | Omission is contractually expected outside R_recent, but the case does not provide concrete E, test R, exact createdAt, or a fixture record beyond the generic row. |
| FSR-17 | PARTIAL | Deleted COPY result behavior matches API, but exact project/revision states and full result fields are not fixture-bound. |
| FSR-18 | PARTIAL | Correct recent terminal noncommit lookup, but full item timestamps/result are incomplete and the test R_recent injection is not defined as a test harness configuration. |
| FLT-01 | PASS | Inclusive boundary predicate is explicit and uses named test E/R and equality fixture value; no side effects. |
| FLT-02 | PASS | Exact one-microsecond-outside exclusion is explicit and record remains retained. |
| FLT-03 | PASS | Exact one-microsecond-inside inclusion is explicit. |
| FLT-04 | PASS | Untrusted time causes one exact 503 with no partial results or state mutation. |
| FLT-05 | PARTIAL | State-only unresolved list under clock loss is correct, but the named FX row does not instantiate an exact old unresolved DTO or its state. |
| FLT-06 | PASS | Invalid immutable timestamp produces one 500, no partial page, and preserved evidence. |
| FLT-07 | PARTIAL | Tie ordering is specified but the catalogue provides only one case-local row; the second ID/time and exact cursor are not fixture values. |
| FLT-08 | PASS | Owner-bound cursor submitted by another owner has exact 400 pointer and no disclosure. |
| FLT-09 | FAIL | Exact cursor literal is not defined as an API-valid cursor bound to owner/query/filter/R_recent/limit/last tuple; decoded content only names a fixture. Exact required response token cannot be generated from documented rules. |

## Fixture catalogue and exact-value findings

RECOVERY_ACCEPTANCE_FIXTURES.md has 92 case anchors and useful shared UUID aliases, UTC microsecond instants, exact mutation bodies, and one copy response example. Structural inventory shows every matrix FX reference has a matching catalogue anchor. This confirms presence, not semantic completeness.

The per-case table supplies one synthetic intent/attempt/logical/delivery/project/revision/receipt tuple per case, with default instants T0/D1/T0. This does not fully represent cases requiring multiple concurrent records (MRC-09, FSR-07, FLT-07, FLT-09) unless separate rows are explicitly provided. FLT-09 does provide the three intent IDs/timestamps and full A/B/C projections, so its row membership is reconstructible; its exact continuation cursor is not. The common fixture table does not contain latest-attempt startedAt or per-attempt stateChangedAt, even though the API latestAttempt requires both and cases repeatedly demand a full DTO. “Fixture-bound,” “matching the live attempt,” and “exact fixture timestamps” are not literal values.

attemptId appears in every case fixture and conventions describe it as the identity of one admitted execution, but the public union deliberately omits it and the proposed logical data-model attempt projection specifies attemptNumber and attempt fields without an attemptId field. This is not necessarily a public API defect, but the catalogue should clarify whether it is a private database fixture key, how it maps to a persisted attempt row, and why it is not part of the asserted public result. Current test rows do not use this column in their expected wire projection.

## FLT-09 reconstruction

The dataset and state movement are otherwise deterministic: initial unresolved A/B/C order by (createdAt,intentId); page 1 [A,B], then C commits before continuation; current-state page 2 is empty; restarted recent list [A,B,C]; item lookup for C returns its full committed projection. API live pagination permits this movement. The blocker is the exact next cursor: CURSOR_FLT09_AFTER_B is an arbitrary base64 token whose decoded payload omits every required binding other than an informal fixture label. The test needs either a deterministic valid cursor fixture generated by a documented test signing/key procedure or an assertion that checks a non-null opaque token and uses the returned token without asserting undocumented bytes. That second option requires a separate matrix correction; this audit did not change the expectation.

## CPY-01 and OR-02 gating

CPY-01 now correctly identifies the currently active pre-intent route/receipt baseline and says that no intent or attempt exists there. Its first successful POST is a single 201 with exact project/revision envelope values from the catalogue. However, the row also narrates a lost-ack branch (operation lookup and no blind retry) without a second action/expected operation-GET response in that case. Keep CPY-01 as first-write coverage and give the recovery branch its own deterministic case if it remains part of the acceptance claim.

CPY-04's preapproval behavior is clear and safe: OR-02 pending → 409 STUDIO_OPERATION_UNAVAILABLE, after authorization and before reservation/admission/receipt or business side effects. CPY-10 is explicitly hypothetical, but OR02_APPROVAL_CPY10 is only a UUID entry; no exact approval record is provided with owner decision identifier, status, scope, and policy version. It cannot demonstrate the stipulated conditional branch. The current project state must not execute CPY-10 as an approved path.

The original CPY-04 is shown as primary replacement with CPY-10 supporting. Because the old scenario's intended typed-payload copy success is not satisfied by the new 409, its primary assertion is not preserved. Conditional future coverage cannot make that original behavior currently testable while OR-02 is pending. Record that coverage as conditional, not complete.

## All 41 original scenario mappings

Every original ID has a row; all current primary and supporting IDs exist in the 92-case matrix. Mapping existence is structurally complete, but CPY-04's original successful capability is conditional and not covered in the current owner state. Other supporting links that test adjacent branches do not replace the primary scenario, as the table says. The table below transcribes current primary/supporting assignments and independently assesses whether the stated original intent remains covered.

| Original | Primary | Supporting (not substitutes) | Audit result |
|---|---|---|---|
| ARC-01 | ARC-01 | — | PARTIAL — archive fixture values incomplete. |
| ARC-02 | ARC-02 | — | PARTIAL — stored schema/archive values incomplete. |
| ARC-03 | ARC-03 | — | PARTIAL — exact response fixture incomplete. |
| ARC-04 | ARC-04 | ARC-07, ARC-08, ARC-09, ARC-11 | PARTIAL — branches are split, but exact archive fault inputs are absent. |
| ARC-05 | ARC-05 | — | PARTIAL — current-head fixture incomplete. |
| ARC-06 | ARC-06 | ARC-10 | PARTIAL — output/revision fixture incomplete. |
| CPY-01 | CPY-01 | CPY-09 | PARTIAL — first-write primary preserved; lost-ack branch is only embedded narrative. |
| CPY-02 | CPY-02 | — | PARTIAL — ArchiveOnly response values absent. |
| CPY-03 | CPY-03 | — | PARTIAL — G6 preserved; full attempt DTO values absent. |
| CPY-04 | CPY-04 | CPY-10 | PARTIAL — primary now rejection; original typed-copy success is conditional on pending OR-02. |
| CPY-05 | CPY-05 | — | PARTIAL — destination-decoder branch preserved, full attempt fixture absent. |
| CPY-06 | CPY-06 | — | PARTIAL — submitted-schema rejection preserved, follow-up DTO incomplete. |
| CPY-07 | CPY-07 | CPY-08 | PARTIAL — rollback/unknown split preserved; exact attempt DTO data incomplete. |
| DR-01 | DR-01 | — | PARTIAL — branch correct, exact head fixture absent. |
| DR-02 | DR-02 | DR-09, DR-10 | PARTIAL — GET and mutation branches split, attempt fixture incomplete. |
| DR-03 | DR-03 | CPY-06, DR-06, DR-11, DR-12 | PARTIAL — primary decoder failure preserved; adjacent cases remain supplemental; exact input fixture absent. |
| DR-04 | DR-04 | — | PARTIAL — corruption setup lacks exact row values. |
| DR-05 | DR-05 | — | PARTIAL — mismatch values absent. |
| DR-06 | DR-06 | DR-01 | PARTIAL — semantic branches preserved; archive fixture incomplete. |
| DR-07 | DR-07 | ARC-06, ARC-10, DR-13 | PARTIAL — branches preserved; full successful output fixture absent. |
| DR-08 | DR-08 | — | PARTIAL — timeout point/revision values absent. |
| MRC-01 | MRC-01 | MRC-21 | PASS — exact reservation fields and concurrency extension align. |
| MRC-02 | MRC-02 | MRC-12, MRC-13, MRC-14, MRC-20, MRC-22, MRC-26 | PASS — replay and distinct key-reuse branches align. |
| MRC-03 | MRC-03 | — | PASS — missing-intent G4 rejection is coherent. |
| MRC-04 | MRC-04 | — | PARTIAL — committed result values/attempt times incomplete. |
| MRC-05 | MRC-05 | MRC-24 | PARTIAL — receipt expiry branch is present; DTO values incomplete. |
| MRC-06 | MRC-06 | MRC-27, MRC-28, MRC-29, MRC-30, MRC-31 | PARTIAL — original rollback primary remains; supporting cases correctly labeled, but exact item projection is incomplete. |
| MRC-07 | MRC-07 | — | PARTIAL — unknown branch correct; attempt data incomplete. |
| MRC-08 | MRC-08 | MRC-15, MRC-25 | PARTIAL — reservation ack-loss branches present; full DTO/record proof incomplete. |
| MRC-09 | MRC-09 | FLT-07, FLT-08, FLT-09 | PARTIAL — three-item membership not fixture-defined; FLT-09 continuation cursor invalid. |
| MRC-10 | MRC-10 | MRC-16 | PASS — missing/expired and unavailable cases distinguished. |
| MRC-11 | MRC-11 | — | PASS — foreign locator masked by uniform 404. |
| FSR-01 | FSR-01 | FSR-13, FSR-14 | PARTIAL — correct recent branch; R_recent is pending and full projections incomplete. |
| FSR-02 | FSR-02 | — | PARTIAL — noncommit discovered, exact DTO timestamps incomplete. |
| FSR-03 | FSR-03 | FSR-15 | PARTIAL — unknown/processing are separated but attempt fixtures incomplete. |
| FSR-04 | FSR-04 | — | PASS — PREPARED fresh-session discovery with zero attempts is exact enough. |
| FSR-05 | FSR-05 | FSR-10 | PARTIAL — receipt-expiry terminal discovery present, item fields incomplete. |
| FSR-06 | FSR-06 | FSR-11 | PASS — absent and unavailable outcomes separated. |
| FSR-07 | FSR-07 | FLT-07, FLT-08, FLT-09 | PARTIAL — exact 3-row dataset and page boundary are not supplied for FSR-07. |
| FSR-08 | FSR-08 | FSR-17 | PARTIAL — deletion branch is present; exact result fields incomplete. |
| FSR-09 | FSR-09 | — | PASS — owner switch, list exclusion and masked lookup are explicit. |

## Cross-document consistency and regressions

The API and Data Model agree on route-specific logical IDs (operationId for CREATE/COPY, requestId for SAVE), server intentId, separate delivery correlation, the MutationRecoveryItem union, five core retained states plus conditional RETRYABLE, owner-scoped item lookup, and no inference of noncommit from missing receipt/evidence. API latestAttempt requires attempt timestamps that the catalogue omits for many cases. API cursor binding and FLT-09's literal cursor disagree. The matrix's OR-02 policy and tracking documents keep the capability pending, but the primary mapping overstates original CPY-04 coverage.

The API's G1–G10 precedence and MRC-03's G1–G4 execution are coherent. CPY-04's pre-approval rejection follows the archive-copy proposal and its no-side-effect boundary. The proposed API remains explicitly unapproved/unimplemented; UX and release docs do not claim live behavior. Earlier requirements for current-head editable reopen, historical ArchiveOnly restrictions, receipt expiry/replay, watermark trust, owner scoping, and no-new-ID while outcome is unknown are not weakened by the examined current clauses. No concrete regression was found in those normative rules; the blocker is fixture/case evidence sufficiency.

## Owner decisions and authorization

Verified against OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md and tracking language in OWNER_DECISIONS_REQUIRED.md, OPEN_QUESTIONS.md, and PROJECT_STATUS.md:

| Decision | Current state | Audit note |
|---|---|---|
| OR-01 | Pending | Recovery scope/discovery remains proposed. |
| OR-02 | Pending | Copy/pin/version behavior remains pending; CPY-10 must stay hypothetical. |
| OR-03 | Pending | Retry, deadline, receipt/evidence retention, and R_recent remain unapproved. |
| OR-04 | Pending | Canonical profile/fixture approval remains pending. |
| OR-05 | Pending | Cursor and filter policy remains pending. |
| OR-06 | Conditional | Applies if legacy preflight finds unrecoverable rows. |
| OR-07 | Pending evidence | Feasibility and production limits remain open. |
| OR-08 | Pending | Detailed contract approval remains pending; not authorized to start. |
| OR-09 | Not authorized | Phase 7 is not authorized. |

The recovery ledger/API, evidence-retention choices, recovery list, fresh-session queue, retry and OR-02 copy behavior remain proposals. Nothing in the fixture catalogue records an actual owner approval.

## Integrity and baseline checks

Read-only checks found 92 case rows and 92 unique case IDs; all 92 FX references resolve to one catalogue anchor; 41 mapping rows exist and reference current IDs. These checks do not establish semantic coverage or runtime behavior.

| File | SHA-256 observed | Recorded baseline | Result |
|---|---|---|---|
| docs/OD_R3_OD_R4_CLOCK_READ_RECOVERY_FINAL_CORRECTIONS.md (31-case historical baseline) | 04BDF79C6AF9B46E650BA61B7B7945239CED7C6A6512A8541B7CDCCB515FF6A9 | 04BDF79C6AF9B46E650BA61B7B7945239CED7C6A6512A8541B7CDCCB515FF6A9 | Match |
| docs/CONFIGURATION_FINGERPRINT_VECTORS.json | 52BE1DABAF3D168384017341C74AB2E137AC34F8286E70723B98E0E4B7565 | 52BE1DABAF3D168384017341C74AB2E137AC34F8286E70723B98E0E4B7565 | Match |
| docs/CONFIGURATION_FINGERPRINT_INPUT_VECTORS.json | 27BCB85FA5EE4678E92951DF44B3E74BE150DECEA47DA502CCE18EAEB1997775 | 27BCB85FA5EE4678E92951DF44B3E74BE150DECEA47DA502CCE18EAEB1997775 | Match |

The two current fingerprint fixture files are unchanged relative to their recorded hashes. This proves byte identity only. It does not prove that positive hashes are produced by a production canonicalizer or that any of the 17 rejection cases execute correctly.

Current document SHA-256 values recorded for audit identification:

| Document | SHA-256 |
|---|---|
| docs/RECOVERY_ACCEPTANCE_FIXTURES.md | 16DC522FA14EB5E554DADBA8A52E5C24CB5BA925FA3D65B155D967E2E3BAA418 |
| docs/OD_R3_OD_R4_RECOVERY_FIXTURE_AND_TRACEABILITY_CORRECTIONS.md | 2DDFD33702ED9A1DD05DFC5BA01B2FFAD2179C1512AAB53780D21613388E1479 |
| docs/OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md | 7EC768498781FF1E0A2632406B461E2F627F56468989AF7BE907D11AA831B267 |
| docs/API_SPECIFICATION.md | 5C93CCD8596DB7DD97F8661327818524D411AF15E7A500581DFBE52B85E62ADC |
| docs/DATA_MODEL.md | 4BD0BC00A719B5F803B7A68EB2CE52D08085DC7444FB03B6AF1E7E266AA66266 |

The 31-case baseline remains byte-identical to its recorded hash. The matrix says 91 previous case IDs are retained plus CPY-10, but the previous 91-case matrix was not separately hash-pinned in the reviewed preservation record; therefore semantic/baseline byte identity of those case descriptions cannot be established from a recorded hash here. Case IDs and original 41 mapping rows were structurally checked only.

## Required next step

Return the package for documentation correction: define a valid deterministic test cursor or remove the exact opaque-token expectation through an authorized matrix correction; add exact attempt timestamps and complete multi-row fixtures wherever full DTO/page outcomes are asserted; provide a fully specified hypothetical OR-02 approval fixture; split CPY-01's lost-ack sequence into its own case; and correct the CPY-04 original-scenario primary mapping so it does not claim an unapproved branch is covered. Then obtain a new independent re-audit. OR-08, Phase 7, and studio implementation remain NOT READY and unauthorized.

## Audit file integrity

Only this audit report is created by this reviewer. No contract, matrix, fixture, owner-decision, application, or infrastructure file was modified. No Git stage, commit, remote, or push action was performed. The repository is on master, has no commit yet, and has no configured remote; workspace files are untracked, so the index contains no staged project files.
