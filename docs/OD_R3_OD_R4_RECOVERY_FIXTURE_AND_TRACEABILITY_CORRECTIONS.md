# OD-R3 / OD-R4 Recovery Fixture and Traceability Corrections

## Status

Milestone 6.34 is a documentation-only correction. The recovery API and durable recovery record remain proposals; this report does not declare readiness for owner review, implementation readiness, feasibility, or authorization. Phase 7 / Milestone 7 remains NOT READY and unauthorized. OR-08 must not start.

## Milestone 6.33 blocker dispositions

| Blocker | Disposition | Normative source and evidence |
|---|---|---|
| Shared exact fixture values absent from many of 91 cases | Addressed at documentation level with a single catalogue and a fixture-reference cell for each matrix case. | RECOVERY_ACCEPTANCE_FIXTURES.md contains shared role aliases, UTC microsecond instants, per-case role-separated literal UUIDs, exact copy response fixture, state/result projections, and named owner-policy dependencies. The matrix has 92 cases after adding CPY-10; all 91 former IDs are preserved. |
| FLT-09 had “may omit” outcome | Corrected to a single dataset, cursor, page size, order, state transition, exact page memberships, and restart/item results. | Matrix FLT-09 and catalogue section “FLT-09 exact dataset”. |
| CPY-01 pre-intent lifecycle point unclear | Defined as the currently active approved route/receipt baseline before separately approved/deployed mutation-intent APIs; no intent/attempt exists in that baseline. | API_SPECIFICATION.md, “Proposed owner mutation recovery” and “Copy reconciliation”; matrix CPY-01. |
| CPY-04 implied unapproved OR-02 capability | Split into deterministic pre-approval rejection CPY-04 and test-only conditional post-approval CPY-10. | API_SPECIFICATION.md, “Archive-only source and copy behavior”; matrix CPY-04/CPY-10. OR-02 remains Pending. |
| 41 original-to-replacement mappings overinclusive | Replaced the single coverage list with primary replacements and separately labeled supporting cases; original direct case is primary when retained. | Matrix “Traceability from all 41 original cases”; MRC-27–31 and adjacent branches are supporting only where they do not reproduce the original assertion. |

## Fixture catalogue

The catalogue is the shared source of synthetic identities, times, exact CREATE/SAVE/COPY JSON bodies, and state/result projections, not a second business contract. It defines owner/actor UUIDs, project/source/destination and revision UUIDs, logical operation/request IDs, intent/attempt/delivery/receipt identity namespaces, UTC timestamp boundary values, recent-filter test time, full copy envelope sample, and FLT-09's exact three-item dataset. Every case row links to an FX-case entry. The API remains authoritative for DTO schemas and result-state rules; each matrix row selects the exact state, result branch, status, and code.

The catalogue reuses the existing PAPER-resolve-and-normalize fixture digest only as a synthetic copy response example; neither fingerprint fixture file was changed. Test-only PT1H and other injected values are not production horizons or retention settings.

## Corrected case specifics

### CPY-01

Pre-intent means the current approved copy route and receipt behavior before the proposed intent/recovery API is separately approved and deployed; it is not a request-selectable alternate mode after activation. One complete typed copy with a new operationId and no prior receipt returns 201 with the API-declared {project:Project,revision:Revision} envelope populated by the exact catalogue fixture. Exactly one destination/revision/pin set/receipt is created; no intentId or attempt record exists. If acknowledgment is lost, the client displays Outcome unknown, retains the same operationId/body/deadline, and uses the existing owner-scoped operation lookup. A 404 is not proof of noncommit; no new identity or blind retry is permitted.

### FLT-09

With test-only R_recent=PT1H and trusted E=2030-01-01T00:10:00.000000Z, rows A/B/C are ordered by exact createdAt and intentId. Page 1, unresolved limit 2, is exactly A,B with nextCursor equal to CURSOR_FLT09_AFTER_B. C transitions from OUTCOME_UNKNOWN to COMMITTED at 00:04 before continuation. Page 2 on unresolved is exactly empty with null cursor. Restart on recent limit 3 returns exactly A,B,C, with C committed; item GET returns the identical full committed C item. This tests live list filtering/pagination; it does not assert snapshot pagination or set production R_recent.

### CPY-04 and CPY-10

While OR-02 is Pending, the OR-02-dependent ArchiveOnly-source copy with a separately submitted typed payload returns 409 STUDIO_OPERATION_UNAVAILABLE before reservation/admission and without destination, revision, receipt, attempt, pin, counter, or generation side effects. CPY-10 is a separate test-only hypothetical that requires a recorded OR-02 approval fixture whose scope explicitly enables the path. It expects the exact API Project/Revision envelope and normal ownership, schema, pin, decoder, and readback checks. CPY-10 is not evidence of owner approval and must not be enabled in production.

## Traceability

The matrix contains all 41 original scenario IDs. Each has a primary replacement column and a separate supporting-case column. When the original case ID remains, it is the primary replacement; one-to-many branches are supporting extensions unless they independently carry the original complete assertion. The [authoritative 41-row primary/supporting mapping](OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md#traceability-from-all-41-original-cases) is maintained in the acceptance matrix to avoid a competing copy. No original scenario is removed. CPY-10 is supporting coverage for CPY-04 and does not replace the pre-approval behavior.

Existing case IDs preserved: 91/91. Added: CPY-10 only. Current total: 92 unique IDs. Family counts are ARC 11, CPY 10, DR 13, MRC 31, FSR 18, FLT 9.

## Cross-document synchronization

Updated API specification for pre-intent baseline and OR-02 unavailable behavior; data model, security, UX flows, screen specifications, test strategy, release criteria, owner-review package, owner decision register, open questions and project status link to the fixture catalogue and state its test-only/pending boundary. The matrix itself is updated with fixture references, deterministic CPY/FLT cases, and primary/supporting mapping. Historical audit reports, including the Milestone 6.33 verdict and case assessments, are preserved unchanged.

Owner decisions remain exactly: OR-01 Pending; OR-02 Pending; OR-03 Pending; OR-04 Pending; OR-05 Pending; OR-06 Conditional; OR-07 Pending evidence; OR-08 Pending; OR-09 Not authorized.

## Verification and evidence

Structural checks performed:

- Matrix case rows: 92; unique IDs: 92; all 91 pre-existing IDs retained.
- Fixture entries: 92 including gated CPY-10; matrix rows have an explicit fixture reference.
- Original scenario mapping rows: 41; primary and supporting columns are separate. References were checked against the matrix IDs.
- FLT-09 has one expected response per query and exact membership/order.
- CPY-01 uses the API-declared Project/Revision envelope; CPY-04 and CPY-10 are separated by explicit OR-02 approval status.
- Owner states are unchanged.
- Cross-document fixture links were checked for target files and named anchors.

Preservation hashes, matching recorded baselines:

- docs/OD_R3_OD_R4_CLOCK_READ_RECOVERY_FINAL_CORRECTIONS.md: 04BDF79C6AF9B46E650BA61B7B7945239CED7C6A6512A8541B7CDCCB515FF6A9 (31-case historical baseline).
- docs/CONFIGURATION_FINGERPRINT_VECTORS.json: 52BE1DABAF3D168384017341C74AB2E137AC34F8286E70788623B98E0E4B7565.
- docs/CONFIGURATION_FINGERPRINT_INPUT_VECTORS.json: 27BCB85FA5EE4678E92951DF44B3E74BE150DECEA47DA502CCE18EAEB1997775.

These checks establish literal/hash and document structure integrity only. No application, database, browser, implementation, rejection, or feasibility tests were run. No runtime behavior, production canonicalizer, or studio capability is claimed verified. No fingerprint fixture or historical audit report was modified.

## Files changed

- docs/API_SPECIFICATION.md
- docs/DATA_MODEL.md
- docs/SECURITY_DESIGN.md
- docs/UX_FLOWS.md
- docs/SCREEN_SPECIFICATIONS.md
- docs/TEST_STRATEGY.md
- docs/RELEASE_CRITERIA.md
- docs/OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md
- docs/OWNER_DECISIONS_REQUIRED.md
- docs/OPEN_QUESTIONS.md
- docs/PROJECT_STATUS.md
- docs/OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md
- docs/RECOVERY_ACCEPTANCE_FIXTURES.md (created)
- docs/OD_R3_OD_R4_RECOVERY_FIXTURE_AND_TRACEABILITY_CORRECTIONS.md (created)

The exact worktree file list must be checked at completion. Git has no initial commit or remote; no staging or commit is performed.

## Remaining limitations and next step

The recovery DTO, recovery API/ledger/queue, copy policy, receipt/evidence retention, retry, cursor and time-policy values remain proposals pending their owner decisions. The per-case catalogue gives deterministic literal IDs/timestamps; it does not implement or prove behavior. A fresh independent documentation re-audit must assess the corrections before any owner-readiness conclusion. Separate feasibility, user validation, visual-reference approval, detailed contract approval, implementation verification and Phase 7 authorization gates remain open.

## Milestone 6.36 successor status

The [Milestone 6.36 correction report](OD_R3_OD_R4_RECOVERY_CURSOR_FIXTURE_COPY_TRACEABILITY_CORRECTIONS.md) retains all 92 cases recorded here and adds CPY-11, so the current matrix has 93 cases. It corrects cursor testing to capture/reuse the opaque response token, completes the named multi-row sets and common attempt timestamp fixtures, separates CPY-01 from the CPY-11 lost-ack branch, and marks the original CPY-04 success behavior as conditional on OR-02 rather than covered by its pre-approval rejection. This is a successor status note; it does not change the historical scope/results recorded above.
