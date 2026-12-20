# Recovery Cursor, Fixture, and Copy Traceability Corrections

**Status:** Documentation correction record only. This package does not declare the contracts ready for owner review, approve any owner decision, or authorize Phase 7 / OR-08.

## Scope and governing evidence

This follow-up addresses the five blocker groups in [the Milestone 6.35 independent audit](OD_R3_OD_R4_RECOVERY_FIXTURE_TRACEABILITY_INDEPENDENT_REAUDIT.md). Governing cursor and recovery semantics remain in [API_SPECIFICATION.md](API_SPECIFICATION.md), [DATA_MODEL.md](DATA_MODEL.md), and [SECURITY_DESIGN.md](SECURITY_DESIGN.md). Literal synthetic data is in the single [recovery fixture catalogue](RECOVERY_ACCEPTANCE_FIXTURES.md); case behavior and the primary/supporting map are in the [acceptance matrix](OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md#acceptance-case-matrix).

The previous audit is preserved unchanged. No application, database, browser, implementation, rejection, or feasibility tests were performed.

## Finding dispositions

| Milestone 6.35 finding | Correction and current disposition | Normative/source locations | Remaining limit |
|---|---|---|---|
| FLT-09 literal cursor was not contract-valid | Removed the fabricated literal. FLT-09 now captures the non-null cursor returned by page one and submits that exact value for page two. The API and data model state the semantic bindings and explicitly make token bytes opaque. | API `Pagination` and `Proposed owner mutation recovery`; DATA_MODEL recovery cursor paragraph; fixture catalogue `FLT-09 opaque cursor fixture`; matrix FLT-09. | No byte-for-byte golden cursor is claimed. The public encoding/signature/key contract is not specified and OR-05 remains Pending. A fresh independent reviewer must confirm semantic capture/replay is sufficient for documentation approval. |
| Attempt timestamps and multi-row datasets were incomplete | Added exact common start/transition instants and explicit row data for DS-MRC-09, DS-FSR-07, DS-FLT-07, and the existing complete FLT-09 dataset. Added separate FLT-07 project/revision identities to avoid impossible same-project concurrent version-two results. Added exact archive integrity/readback fixtures and a per-case coverage index. | Fixture catalogue `Common UTC instants`, `Exact attempt timestamp composition`, `Complete multi-row datasets`, `Exact archive/readback fixtures`, and `Per-case fixture coverage index`; matrix rows MRC-09, FSR-07, FLT-07, FLT-09, ARC-01–11, and DR-05. | The new values are documentation fixtures, not observed runtime values. Archive-profile serialization interoperability remains unresolved as explicitly recorded in the catalogue. |
| CPY-04 primary mapping did not cover the original success branch | Changed the original CPY-04 primary path to CPY-10, explicitly conditional on future actual OR-02 approval; CPY-04 is supporting coverage for the current rejection while OR-02 is Pending. The mapping no longer claims that rejection replaces success. | Matrix `Traceability from all 41 original cases`, rows CPY-04; OWNER_REVIEW_PACKAGE OR-02 and recovery case note. | The original success scenario cannot execute under current owner state. Conditional coverage is not current authorization. |
| CPY-10 approval fixture was only a UUID | Added a scoped `HYPOTHETICAL_TEST_ONLY` record with fixture ID, synthetic approver, decision literal, timestamp, operation/source/destination/schema/pin scope, and explicit isolation from the real owner record. The fixture states that the governing owner-decision model has no binding record schema or revocation/supersession lifecycle. | Fixture catalogue `Hypothetical OR-02 approval fixture — CPY-10 only`; matrix CPY-10; OWNER_REVIEW_PACKAGE OR-02. | Governance schema and record lifecycle remain unresolved. The synthetic fixture is not an owner approval and cannot be used by production behavior or current-state tests. |
| CPY-01 lost-ack path lacked a precise recovery expectation | CPY-01 is only the normal acknowledged pre-intent create-copy path. CPY-11 separately asserts retained operation evidence and exact 200 owner lookup. CPY-12 separately asserts absent/expired evidence and exact 404 while preserving **Outcome unknown**. These two cases have one expected response each. | Matrix CPY-01, CPY-11, CPY-12 and CPY-01 traceability row; fixture catalogue pre-intent override and FX-CPY-11/12; API operation lookup; UX_FLOWS copy recovery. | Missing/expired evidence remains unclassified and does not prove noncommit. No retry or new identity is authorized by these cases. |

## Cursor fixture and semantic bindings

The prior invalid base64-like literal was removed. The test variable `CURSOR_FLT09_PAGE1` is the exact non-null response token produced by the first request; the test must pass the same token unchanged to the next request. Its required semantic context is fully named:

| Binding | FLT-09 value |
|---|---|
| Authenticated owner | `OWNER_A` |
| Route | `/mutation-recovery` |
| Filter | `state=unresolved`; test-only `R_recent=PT1H` context |
| Sort | `createdAt ASC, intentId ASC` |
| Limit | `2` |
| Last tuple | `(2030-01-01T00:02:00.000000Z, 71000000-0000-4000-8000-000000000002)` |
| Initial rows | A/B/C with full projections in the fixture catalogue; page one is A/B |
| Transition between requests | C becomes COMMITTED at `2030-01-01T00:04:00.000000Z` |
| Page two | Empty `unresolved` page, `nextCursor:null`; a fresh `recent` query returns A/B/C |

The API specifies integrity-protected opaque cursors bound to owner, route, filter, recent horizon, limit and last tuple. Neither the API nor the data model specifies byte serialization, signing algorithm, or a test key. This correction therefore does not invent an encoded value. FLT-08 still obtains a genuine cursor from the service as its input and verifies owner mismatch rejection; it does not fabricate a valid cursor. Cursor token bytes, key custody/lifetime, and activation remain subject to OR-05 and implementation design review.

## Fixture and case accounting

The shared fixture catalogue now provides:

- Exact UTC microsecond timestamps for the common one-attempt lifecycle, including `T_ATTEMPT_1` and `T_ROLLBACK_1`; PREPARED has zero attempts and a null `latestAttempt`.
- Explicit attempt-two identities/times for MRC-27 and MRC-28 only.
- Complete three-row response datasets DS-MRC-09, DS-FSR-07, and DS-FLT-07, with exact sorting and page membership.
- Full A/B/C FLT-09 projections, state transition, query inputs and cursor binding.
- Exact valid, unsupported-schema, missing, digest-mismatch, bad-profile, invalid-UTF-8, metadata-mismatch, and readback-mismatch archive fixtures.
- A per-case index mapping every current case ID to its FX row and applicable shared values/datasets.
- A pre-intent override clarifying that generic intent/attempt columns are unused placeholders for CPY-01, CPY-11, and CPY-12; those rows do not imply intent or attempt records.

The matrix preserves all 92 prior case IDs, adds CPY-11, and adds CPY-12 to separate retained from absent/expired operation evidence. Current total: **94 unique cases**: ARC 11, CPY 12, DR 13, MRC 31, FSR 18, FLT 9. The fixture catalogue has 94 unique case anchors and 94 coverage-index rows. Structural inspection found 94 unique case IDs and all 94 matrix FX links resolve to a catalogue anchor. This checks document structure only; it does not prove the cases have been executed or that a runtime implementation conforms.

## CPY-01, CPY-11, and CPY-12 behavior

The active pre-intent copy baseline uses `operationId=COPY_A`, exact `COPY_BODY_A`, source `SRC_A`, and deadline `D1`. CPY-01 is the single acknowledged initial `201` with one destination and revision. It does not create a mutation intent or execution attempt.

CPY-11 fixes the server state as committed with retained owner operation evidence. After the lost `201`, `GET /operations/copy/COPY_A` returns exactly `200 {operationId:COPY_A,projectId:DEST_CPY01,status:ACTIVE,createdAt:2030-01-01T00:00:02.000000Z}`. It causes no write or duplicate. The user can move from Outcome unknown to Saved based on this authoritative result.

CPY-12 fixes the server evidence as absent after retention while the test setup's underlying copy is committed. The same owner lookup returns exactly `404 OPERATION_NOT_FOUND`; it does not create or remove any business state. The client remains **Outcome unknown**. Absence is not proof of noncommit. The original identity is preserved; no retry with a new identity is allowed, and same-identity retry remains unavailable unless a separately approved, provable retry contract permits it.

## Copy approval and original-scenario traceability

OR-02 remains **Pending**. CPY-04 asserts the exact current pre-approval `409 STUDIO_OPERATION_UNAVAILABLE` and no intent, attempt, receipt, destination, revision, pin, or generation-capacity side effect. CPY-10 is the only conditional future success case. Its isolated hypothetical record is not authoritative and must not make CPY-10 executable against current project state.

The all-41 table in the acceptance matrix remains authoritative. Only the affected copy mapping changes:

| Original scenario | Primary replacement | Supporting cases | Scope note |
|---|---|---|---|
| CPY-01 | CPY-01 | CPY-09, CPY-11, CPY-12 | Normal initial copy is primary; CPY-11 and CPY-12 are distinct recovery branches. |
| CPY-04 | CPY-10 (conditional after actual OR-02 approval) | CPY-04 (current rejection) | The original success branch remains gated; current rejection is not a substitute. |

The other 39 mappings are retained unchanged. Their primary/supporting cases are individually listed under `Traceability from all 41 original cases`; this correction adds no new primary mapping for them. Conditional CPY-10 coverage does not authorize production execution.

## Cross-document updates

The copy and fixture scope is reflected in:

- `API_SPECIFICATION.md` and `DATA_MODEL.md`: opaque cursor semantics and no invented encoding/key.
- `RECOVERY_ACCEPTANCE_FIXTURES.md`: timestamp rules, complete multi-row and archive fixtures, CPY-12, pre-intent override, and case coverage index.
- `OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md`: deterministic CPY-11/CPY-12, updated affected mapping, and 94-case count.
- `SECURITY_DESIGN.md`, `UX_FLOWS.md`, and `SCREEN_SPECIFICATIONS.md`: current OR-02 unavailability, retained-evidence success, absent-evidence Outcome unknown, and no new identity.
- `TEST_STRATEGY.md` and `RELEASE_CRITERIA.md`: 94 documentation-defined cases, semantic cursor assertions, and no executed-test claim.
- `OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md`, `OWNER_DECISIONS_REQUIRED.md`, `OPEN_QUESTIONS.md`, and `PROJECT_STATUS.md`: current count, pending policies, and independent re-audit boundary.

`OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md` remains the actual owner-decision record. No `docs/CONTEXT.md` or `docs/decisions.md` is present in this workspace. The historical Milestone 6.35 audit and earlier reports are not rewritten.

## Files changed in this follow-up

- `docs/RECOVERY_ACCEPTANCE_FIXTURES.md`
- `docs/OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md`
- `docs/API_SPECIFICATION.md`
- `docs/DATA_MODEL.md`
- `docs/SECURITY_DESIGN.md`
- `docs/UX_FLOWS.md`
- `docs/SCREEN_SPECIFICATIONS.md`
- `docs/TEST_STRATEGY.md`
- `docs/RELEASE_CRITERIA.md`
- `docs/OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md`
- `docs/OWNER_DECISIONS_REQUIRED.md`
- `docs/OPEN_QUESTIONS.md`
- `docs/IMPLEMENTATION_READINESS.md`
- `docs/PROJECT_STATUS.md`
- `docs/OD_R3_OD_R4_RECOVERY_FIXTURE_AND_TRACEABILITY_CORRECTIONS.md` (successor-status reference only)
- `docs/OD_R3_OD_R4_RECOVERY_CURSOR_FIXTURE_COPY_TRACEABILITY_CORRECTIONS.md` (this report)

## Owner decision states and evidence boundary

The owner record was checked and remains unchanged:

| Decision | State |
|---|---|
| OR-01–OR-05 | Pending |
| OR-06 | Conditional |
| OR-07 | Pending evidence |
| OR-08 | Pending |
| OR-09 | Not authorized |

No decision is inferred from fixture data. In particular OR-02 copy admission, OR-03 retry/receipt/evidence retention, OR-05 cursor format/lifetime, and OR-08 detailed contract approval remain unresolved or unapproved.

Protected hashes were recomputed without editing the corresponding files and match their recorded baselines:

| Protected artifact | SHA-256 |
|---|---|
| `docs/OD_R3_OD_R4_CLOCK_READ_RECOVERY_FINAL_CORRECTIONS.md` (31-case baseline) | `04BDF79C6AF9B46E650BA61B7B7945239CED7C6A6512A8541B7CDCCB515FF6A9` |
| `docs/CONFIGURATION_FINGERPRINT_VECTORS.json` | `52BE1DABAF3D168384017341C74AB2E137AC34F8286E70788623B98E0E4B7565` |
| `docs/CONFIGURATION_FINGERPRINT_INPUT_VECTORS.json` | `27BCB85FA5EE4678E92951DF44B3E74BE150DECEA47DA502CCE18EAEB1997775` |

Hash equality establishes byte integrity of those artifacts only. It does not establish runtime correctness, canonicalizer correctness, rejection behavior, or feasibility. No application, database, browser, implementation, rejection, or feasibility test ran. All 94 acceptance cases remain documentation-defined and unexecuted.

## Remaining limitations and next step

This package is **not declared ready for owner review**. A fresh independent documentation re-audit is required. It should specifically determine whether opaque-token capture/replay is adequate without a byte-level cursor test contract; whether OR-02's hypothetical approval schema can remain a conditional fixture until governance is finalized; and whether fixture composition resolves every DTO and state setup without assumptions. No implementation or readiness claim follows from the corrections.

Phase 7 / Milestone 7 remains **NOT READY** and unauthorized. OR-08 must not start. Paper → Book → Brick scope and priority, the 28-day / 65–85-hour baseline, feasibility, cross-studio user validation, visual-reference approval, and production gates remain unchanged.
