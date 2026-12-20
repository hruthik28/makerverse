# OD-R3 / OD-R4 Recovery DTO, Lookup, and Lifecycle Independent Re-audit

## Executive verdict

**NOT READY FOR OWNER REVIEW.** Milestone 6.32 resolves the three prior findings at the normative level: it declares a public union, enumerates all retained item states, and separates attempt `NOT_COMMITTED` from intent lifecycle. The contract is substantially clearer. However, the acceptance oracle remains incompletely reproducible: it requires fixture-bound exact IDs and timestamps for every recovery item, while most case rows refer to symbolic owners/IDs or general fixture state and no shared fixture catalogue supplies the exact values. A few cases also continue to state outcomes in shorthand rather than specifying all fields of the asserted item, despite the global assertion rule. The corrected contract is suitable for further owner review only after those remaining case-level gaps are closed.

This is a documentation audit. It does not verify implementation, transaction fencing, persistence, or feasibility. OR-08 remains pending; OR-09 remains not authorized; Phase 7 / Milestone 7 remains **NOT READY and unauthorized**.

## Independence and scope

The reviewer is the independent `milestone_631_reviewer` subagent. From its own work history it can affirm that it did not author Milestones 6.26, 6.28, 6.30, 6.31, or 6.32, including the correction documents or substantive contract edits. The reviewer inspected current normative text and the current matrix directly rather than relying on correction summaries.

Inspected: `AGENTS.md`; the Milestone 6.29 and 6.31 audit reports; the Milestone 6.30 and 6.32 correction reports; `docs/API_SPECIFICATION.md`; `docs/DATA_MODEL.md`; `docs/SECURITY_DESIGN.md`; `docs/UX_FLOWS.md`; `docs/SCREEN_SPECIFICATIONS.md`; `docs/TEST_STRATEGY.md`; `docs/RELEASE_CRITERIA.md`; `docs/OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md`; `docs/OWNER_DECISIONS_REQUIRED.md`; `docs/OPEN_QUESTIONS.md`; `docs/PROJECT_STATUS.md`; and the actual acceptance matrix and 41-row traceability section in `docs/OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md`. Governing PRD and architecture were consulted for scope and authorization boundaries.

## Findings for the three Milestone 6.31 issues

### F-01 — Public recovery DTO and matrix vocabulary: resolved with a residual test-oracle gap

`docs/API_SPECIFICATION.md`, heading **Proposed owner mutation recovery (pending owner approval)**, now declares `MutationRecoveryItem = SaveRecoveryItem | CreateRecoveryItem | CopyRecoveryItem`; the names are actual union members, with `identity.kind` as discriminator. It specifies the common required fields, exact identity shapes, required/null fields, `latestAttempt`, state-dependent result shapes, timestamp precision, and absence of undeclared fields. The matrix’s global assertion immediately above **Acceptance case matrix** now requires the full schema for every item/list response. This resolves the previous undeclared-variant defect.

Residual: that global rule says case-specific IDs and timestamps must match exact fixture values, but the documentation package does not provide a shared fixture table or exact values for most case rows. Symbolic values such as `OWNER_A`, `SAVE_A`, `P1`, “fixture-bound,” or “exact common fields equal the reservation fixture” do not define the concrete UUIDs and timestamp set needed to run the oracle independently. In addition, several rows still say only “200 COMMITTED,” “200 NOT_COMMITTED,” or name a per-kind item without restating exact values; the global rule supplies field shape but not the expected record values. F-01 is therefore **PARTIALLY RESOLVED for case-level determinism**, although the schema itself is resolved.

### F-02 — Owner-scoped item lookup for every state: resolved

API heading **Proposed owner mutation recovery** now explicitly says `GET /mutation-recovery/{intentId}` returns the exact item for every retained state: `PREPARED`, `IN_PROGRESS`, `OUTCOME_UNKNOWN`, `RETRYABLE`, `CLOSED_NOT_COMMITTED`, and `COMMITTED`. It defines 404 for absent/foreign/no-longer-retained evidence, 500 for contradictory/corrupt evidence with preservation and fencing, and 503 where trusted-time evidence-retention evaluation cannot be completed. `docs/DATA_MODEL.md`, heading **Proposed durable mutation recovery record (owner approval pending)**, points to the same all-state lookup rule. This resolves the earlier omission of PREPARED and IN_PROGRESS. The owner approval dependency for RETRYABLE remains explicit.

### F-03 — Intent versus attempt lifecycle: resolved at documentation level

API and Data Model now distinguish intent states (`PREPARED`, `IN_PROGRESS`, `OUTCOME_UNKNOWN`, conditional `RETRYABLE`, `COMMITTED`, `CLOSED_NOT_COMMITTED`) from attempt states (`IN_PROGRESS`, `OUTCOME_UNKNOWN`, `NOT_COMMITTED`, `COMMITTED`). `NOT_COMMITTED` is immutable attempt evidence; it is not an intent state. Without OR-03 retry approval, proven noncommit closes the intent as `CLOSED_NOT_COMMITTED`; with separately approved policy, a proven and eligible intent may enter `RETRYABLE`, and the next attempt retains the same logical identity, scope, body/digest, and deadline. Intent terminality, attempt count, latest attempt, timestamps, transitions, and duplicate/concurrent admission are described. MRC-27 and MRC-28 cover conditional retry and concurrent retry admission. Implementation verification is still required.

## Matrix assessment: 91 individual cases

Statuses below are documentation-level only. **PASS** means the case’s stated scenario and response are coherent with the current contract; it does not mean executed. **PARTIAL** means a missing fixture value, underspecified expected projection/UI evidence, or unresolved activation mode prevents a fully reproducible oracle. No case is implementation-tested.

| Case | Status | Independent assessment |
|---|---|---|
| ARC-01 | PASS | ArchiveOnly response fields and non-claims match API. |
| ARC-02 | PASS | Unsupported stored schema remains distinct from decoder loss. |
| ARC-03 | PASS | HistoricalDecoderUnavailable expects only declared fields. |
| ARC-04 | PASS | Missing archive fails without rewriting retained metadata. |
| ARC-05 | PASS | Current-head decoder loss does not fall back to ArchiveOnly. |
| ARC-06 | PASS | Historical derived read is scoped to requested revision and healthy dependencies. |
| ARC-07 | PASS | Digest mismatch prevents decoding and preserves bytes. |
| ARC-08 | PASS | Invalid profile token fails without fallback. |
| ARC-09 | PASS | Invalid encoding fails before decode. |
| ARC-10 | PASS | SavedInputsOnly skips derivation and reports NOT_EVALUATED. |
| ARC-11 | PASS | Metadata mismatch suppresses archive success and decode. |
| CPY-01 | PARTIAL | Pre-intent route mode is named, but its activation/version boundary relative to proposed mandatory intent reservations remains unstated. |
| CPY-02 | PASS | Archive inspection is non-mutating. |
| CPY-03 | PASS | G6 null-configuration rejection and no-business-side-effect result are exact; later item is governed by the global DTO assertion. |
| CPY-04 | PARTIAL | The copy action from an ArchiveOnly source with a separately supplied typed payload remains contingent on OR-02 copy policy; the test states success without explicitly conditioning on that policy’s approval. |
| CPY-05 | PASS | Complete payload with destination decoder unavailable is distinct G7 failure. |
| CPY-06 | PASS | Caller’s unsupported schema is the G7 typed-validation error. |
| CPY-07 | PARTIAL | Exact problem and closed-intent result are stated, but the case relies on shared fixture values not defined in the documents. |
| CPY-08 | PARTIAL | Outcome-unknown state is correct, but its expected IDs/timestamps/common-field values are not concretely fixture-defined. |
| CPY-09 | PASS | Exact business copy receipt replay yields same compact result without duplicate destination. |
| DR-01 | PASS | Current decoder unavailable is distinct and preserves current head. |
| DR-02 | PASS | Decoder loss before invocation fails current-head read safely. |
| DR-03 | PASS | Decoder execution failure is not mislabeled as unsupported caller schema. |
| DR-04 | PASS | Missing relation/pin integrity is detected before decode. |
| DR-05 | PASS | Typed/archive mismatch preserves both forms and fails. |
| DR-06 | PASS | Intentional historical retirement yields ArchiveOnly. |
| DR-07 | PASS | Derived current read has explicit healthy dependencies. |
| DR-08 | PASS | Transient archive-store failure is not corruption. |
| DR-09 | PARTIAL | Closed noncommit transition is consistent, but exact reservation and transition timestamps are not supplied as shared fixture values. |
| DR-10 | PARTIAL | Outcome unknown and fencing are correct; exact item common-field values are not supplied. |
| DR-11 | PARTIAL | G7 unsupported schema behavior is clear; subsequent recovery item projection values remain symbolic. |
| DR-12 | PASS | Current decoder failure preserves saved bytes and has no archive fallback. |
| DR-13 | PASS | Typed no-derivation read succeeds independently of derivation-only resource. |
| MRC-01 | PARTIAL | Reservation fields and initial state are defined, but symbolic project/ID and time values are not in a shared fixture catalogue. |
| MRC-02 | PASS | Exact reservation replay includes declared requestId and immutable body; delivery correlation is distinct. |
| MRC-03 | PASS | G1–G3 pass, G4 rejects missing prepared intent exactly, and later gates/business side effects do not occur. |
| MRC-04 | PARTIAL | Full union is required globally, but the case gives no concrete fixture values for the committed Save item and result. |
| MRC-05 | PARTIAL | Receipt-expiry distinction is sound; exact item identity/result/timestamps are symbolic. |
| MRC-06 | PARTIAL | Closed noncommit result is coherent, but full expected item values rely on unspecified fixtures. |
| MRC-07 | PARTIAL | Unknown outcome is correct; exact recovery item values are not specified. |
| MRC-08 | PARTIAL | PREPARED discovery is correct, but exact response item values beyond state/count remain fixture-dependent. |
| MRC-09 | PARTIAL | State membership/order are precise, but returned item fixture values are not concretely enumerated. |
| MRC-10 | PASS | Expired evidence returns masked 404 and is not treated as noncommit. |
| MRC-11 | PASS | Foreign intent lookup is uniformly masked. |
| MRC-12 | PASS | SAVE reservation deadline reuse has exact conflict behavior. |
| MRC-13 | PASS | COPY scope mismatch under same operation key conflicts after authorization. |
| MRC-14 | PASS | Live receipt digest conflict precedes later validation and prevents duplicate write. |
| MRC-15 | PARTIAL | PREPARED CREATE discovery is defined, but row lacks concrete reservation/list fixture values. |
| MRC-16 | PASS | Recovery-store unavailability returns 503 and does not infer outcome. |
| MRC-17 | PARTIAL | Deadline closure and side effects are described, but exact fixture timestamps/IDs are absent. |
| MRC-18 | PARTIAL | IN_PROGRESS item behavior is correct; live-worker fixture and complete returned values are not enumerated. |
| MRC-19 | PARTIAL | OUTCOME_UNKNOWN distinction is correct; item values are symbolic. |
| MRC-20 | PARTIAL | Reservation replay and separate state lookup are coherent; item fixture values are unspecified. |
| MRC-21 | PASS | Concurrent exact reservations have deterministic one-201/one-200 outcome. |
| MRC-22 | PASS | Changed CREATE deadline conflicts without another reservation. |
| MRC-23 | PASS | Legacy exact receipt replay is an explicit compatibility path before intent requirement. |
| MRC-24 | PARTIAL | Receipt-expired committed result is coherent; exact full item values remain unspecified. |
| MRC-25 | PASS | Lost reservation acknowledgement retries the same logical reservation key. |
| MRC-26 | PASS | COPY deadline reuse has exact conflict and no new intent. |
| MRC-27 | PARTIAL | Has concrete retry timestamps and attempt values; exact reservation fixture ID, all common fields, and actual fixture setup remain referenced but not supplied. |
| MRC-28 | PARTIAL | Concurrency branch is clear and deterministic; required fixture identities and non-latest attempt evidence are not specified. |
| MRC-29 | PARTIAL | SAVE replay response is specified and item is required, but item fixture/result values are not given. |
| MRC-30 | PARTIAL | No mutation resend and unknown status are explicit; full response common values are not concrete. |
| MRC-31 | PARTIAL | Closed committed intent response is clear, but the full item values are fixture-dependent and unspecified. |
| FSR-01 | PARTIAL | Correct `recent` filter and committed SAVE state; item and exact project/revision references are not fixture-defined. |
| FSR-02 | PARTIAL | Full union/state/result now stated; exact identity/timestamps and authoritative fixture evidence are not enumerated. |
| FSR-03 | PARTIAL | Correct unknown state and UI action; item values remain symbolic. |
| FSR-04 | PARTIAL | Complete PREPARED projection shape is named, but fixture-bound IDs/timestamps are not supplied. |
| FSR-05 | PARTIAL | Receipt-expired commit is correct; response remains abbreviated and item values are not fixed. |
| FSR-06 | PASS | Missing/expired evidence remains unknown and cannot authorize retry. |
| FSR-07 | PARTIAL | Pagination sequence/order is exact, but item row schemas/values are not enumerated. |
| FSR-08 | PARTIAL | Deleted CREATE projection is correct; full item result values are missing. |
| FSR-09 | PASS | Account switch and foreign lookup are masked. |
| FSR-10 | PARTIAL | Closed noncommit is explicit; exact item data and proof fixture remain unspecified. |
| FSR-11 | PASS | Store outage is 503 and cached state is not presented as authoritative. |
| FSR-12 | PARTIAL | ACTIVE/PRUNED projection is named but complete item envelope/result values are not fixed. |
| FSR-13 | PARTIAL | Correct recent CREATE query; response item values remain symbolic. |
| FSR-14 | PARTIAL | Correct recent COPY query; response item values remain symbolic. |
| FSR-15 | PARTIAL | Processing state is exact, but latest-attempt/common timestamp fixture values are not enumerated. |
| FSR-16 | PARTIAL | Filter omission is correct; “Show general recovery limitation” has no exact UI evidence/copy. |
| FSR-17 | PARTIAL | Deleted COPY projection is specified by state, but exact DTO result values are absent. |
| FSR-18 | PARTIAL | Full noncommit shape is required, but the exact fixture identity/timestamps and retained proof data are not supplied. |
| FLT-01 | PASS | Inclusive cutoff equality is explicit. |
| FLT-02 | PASS | One-microsecond-before cutoff is excluded without deletion. |
| FLT-03 | PASS | One-microsecond-after cutoff is included. |
| FLT-04 | PASS | Recent query fails closed without trusted E. |
| FLT-05 | PARTIAL | State-only unresolved query is correct; returned full item fixture values are not defined. |
| FLT-06 | PASS | Invalid createdAt fails whole page and preserves record. |
| FLT-07 | PARTIAL | Cursor continuation is precise; full returned item DTOs are not fixed. |
| FLT-08 | PASS | Wrong-owner cursor has exact 400 pointer and no disclosure. |
| FLT-09 | PARTIAL | State movement is described, but “may omit” makes the page membership alternative rather than a single exact oracle; restart/authoritative item outcome should be explicitly tested with fixed page data. |

**Count:** 91 unique IDs verified by direct enumeration: ARC 11, CPY 9, DR 13, MRC 31, FSR 18, FLT 9. Documentation-level assessment: 48 PASS, 43 PARTIAL, 0 FAIL. PARTIAL does not mean behavior is defective; it means the case oracle lacks enough fixed expected values or activation conditions to pass/fail deterministically.

## Original 41-scenario traceability

All 41 original IDs are present in the current traceability table and each maps to at least one existing current case. The original scenarios remain present; added cases extend coverage. Two mapping-quality observations remain:

1. The updated MRC-06 row maps MRC-27–MRC-31, although those cover different retry/replay/unknown/expired-receipt branches, not only the original rollback scenario. The original MRC-06 case still directly covers rollback, so coverage is not lost, but the mapping overstates equivalence and should label the additions as related extensions rather than replacements.
2. Several mappings include cases whose branch is only adjacent to the original scenario (for example DR-03 includes CPY-06, and MRC-06 includes successful replay and unknown outcome cases). These links are safe as supplemental references only; the original case itself must remain the proof of original intent.

| Original IDs | Replacement mapping verification |
|---|---|
| ARC-01–ARC-03 | Directly mapped to same-ID cases; PASS. |
| ARC-04 | ARC-04, ARC-07–ARC-09, ARC-11; missing/corrupt variants separated; PASS. |
| ARC-05 | Same-ID case; PASS. |
| ARC-06 | ARC-06 and ARC-10; derived versus saved-input read split; PASS. |
| CPY-01 | CPY-01 and CPY-09; creation plus receipt replay; PASS, subject to pre-intent mode boundary. |
| CPY-02–CPY-06 | Same-ID direct cases; PASS, except CPY-04 remains OR-02-policy conditional. |
| CPY-07 | CPY-07 and CPY-08; rollback versus unknown outcome; PASS. |
| DR-01 | Same-ID direct case; PASS. |
| DR-02 | DR-02, DR-09, DR-10; read and destination mutation failures split; PASS. |
| DR-03 | DR-03, DR-06, DR-11, DR-12 preserve decoder/schema branches; CPY-06 is adjacent rather than necessary; PASS with mapping note. |
| DR-04 | DR-04 and archive-integrity branches ARC-04/07–09/11; PASS. |
| DR-05 | DR-05, CPY-07, CPY-08; typed mismatch and copy outcome branches; PASS. |
| DR-06 | DR-06 and DR-01 contrast historical retirement/current head; PASS. |
| DR-07 | DR-07, ARC-06, ARC-10, DR-13; derived and no-derivation branches; PASS. |
| DR-08 | Same-ID direct case; PASS. |
| MRC-01 | MRC-01 and MRC-21; reservation and concurrent reservation; PASS. |
| MRC-02 | MRC-02, MRC-12–14, MRC-20, MRC-22, MRC-26; exact replay and changed-key/body cases; PASS. |
| MRC-03 | Same-ID direct case; PASS. |
| MRC-04–MRC-05 | Same-ID plus MRC-24 for receipt-expiry branch; PASS. |
| MRC-06 | Same-ID preserves rollback; MRC-27–31 are related extensions, not equivalent replacements; PARTIAL mapping precision. |
| MRC-07 | MRC-07 and MRC-19; unknown outcome/no live worker; PASS. |
| MRC-08 | MRC-08, MRC-15, MRC-25; SAVE/CREATE reservation ack loss and replay; PASS. |
| MRC-09 | MRC-09, FLT-07–09; state ordering/pagination transitions; PARTIAL because FLT-09 leaves page outcome as “may omit.” |
| MRC-10 | MRC-10, MRC-16; absent/expired versus unavailable; PASS. |
| MRC-11 | MRC-11 and FSR-09; foreign lookup/account switch; PASS. |
| FSR-01 | FSR-01, FSR-13, FSR-14; SAVE/CREATE/COPY terminal discovery; PASS. |
| FSR-02 | FSR-02, FSR-10, FSR-18; noncommit item/recent discovery; PASS with fixture-value gap. |
| FSR-03 | FSR-03, FSR-15, MRC-18–19; processing versus unknown; PASS with fixture-value gap. |
| FSR-04 | FSR-04, MRC-08, MRC-15; PREPARED discovery; PASS with fixture-value gap. |
| FSR-05 | FSR-05, MRC-24; commit after receipt expiry; PASS with projection gap. |
| FSR-06 | FSR-06, MRC-10; missing evidence not noncommit; PASS. |
| FSR-07 | FSR-07, FLT-07–09; pagination and transition; PARTIAL due FLT-09. |
| FSR-08 | FSR-08, FSR-17; deleted CREATE/COPY destinations; PASS with projection gap. |
| FSR-09 | FSR-09 and MRC-11; ownership masking; PASS. |

## Cross-contract review

### Exact 41-row mapping audit

The following reproduces the source matrix's exact original-to-replacement mapping and independently assesses the mapping quality:

| Original ID | Replacement IDs | Assessment |
|---|---|---|
| ARC-01 | ARC-01 | PASS — direct. |
| ARC-02 | ARC-02 | PASS — direct. |
| ARC-03 | ARC-03 | PASS — direct. |
| ARC-04 | ARC-04, ARC-07, ARC-08, ARC-09, ARC-11 | PASS — integrity branches split. |
| ARC-05 | ARC-05 | PASS — direct. |
| ARC-06 | ARC-06, ARC-10 | PASS — derivation/no-derivation split. |
| CPY-01 | CPY-01, CPY-09 | PARTIAL — direct scenario plus replay; legacy/pre-intent mode boundary unresolved. |
| CPY-02 | CPY-02 | PASS — direct. |
| CPY-03 | CPY-03 | PASS — direct. |
| CPY-04 | CPY-04 | PARTIAL — OR-02 copy-admission policy remains pending. |
| CPY-05 | CPY-05 | PASS — direct. |
| CPY-06 | CPY-06 | PASS — direct. |
| CPY-07 | CPY-07, CPY-08 | PASS — rollback/unknown split. |
| DR-01 | DR-01 | PASS — direct. |
| DR-02 | DR-02, DR-09, DR-10 | PASS — read/mutation branches split. |
| DR-03 | DR-03, CPY-06, DR-06, DR-11, DR-12 | PARTIAL mapping precision — CPY-06 is adjacent; DR-03/DR-12 preserve decoder failure. |
| DR-04 | DR-04 | PASS — direct. |
| DR-05 | DR-05 | PASS — direct. |
| DR-06 | DR-06, DR-01 | PASS — historical/current contrast. |
| DR-07 | DR-07, ARC-06, ARC-10, DR-13 | PASS — derived and saved-input paths. |
| DR-08 | DR-08 | PASS — direct. |
| MRC-01 | MRC-01, MRC-21 | PASS — reservation/concurrent reservation. |
| MRC-02 | MRC-02, MRC-12, MRC-13, MRC-14, MRC-20, MRC-22, MRC-26 | PASS — replay and conflict branches. |
| MRC-03 | MRC-03 | PASS — direct. |
| MRC-04 | MRC-04 | PASS — direct. |
| MRC-05 | MRC-05 | PASS — direct. |
| MRC-06 | MRC-06, MRC-27, MRC-28, MRC-29, MRC-30, MRC-31 | PARTIAL mapping precision — MRC-06 covers rollback; later IDs are extensions, not replacements. |
| MRC-07 | MRC-07, MRC-19 | PASS — unknown/no-worker branch. |
| MRC-08 | MRC-08, MRC-15, MRC-25 | PASS — reservation ack loss and same-key replay. |
| MRC-09 | MRC-09, FLT-07, FLT-08, FLT-09 | PARTIAL — FLT-09 leaves page membership open (“may omit”). |
| MRC-10 | MRC-10, MRC-16 | PASS — expired/unavailable distinction. |
| MRC-11 | MRC-11 | PASS — direct. |
| FSR-01 | FSR-01, FSR-13, FSR-14 | PASS — SAVE/CREATE/COPY discovery. |
| FSR-02 | FSR-02 | PASS — direct. |
| FSR-03 | FSR-03, FSR-15 | PASS — unknown/processing. |
| FSR-04 | FSR-04 | PASS — direct. |
| FSR-05 | FSR-05, FSR-10 | PASS — retained commit/noncommit after receipt expiry. |
| FSR-06 | FSR-06, FSR-11 | PASS — missing evidence/store outage. |
| FSR-07 | FSR-07, FLT-07, FLT-08, FLT-09 | PARTIAL — FLT-09 leaves page membership open. |
| FSR-08 | FSR-08, FSR-17 | PASS — deleted CREATE/COPY results. |
| FSR-09 | FSR-09 | PASS — direct ownership/account-switch case. |

- All 41 source IDs are present and every listed replacement ID exists in the 91-case matrix.
- The mapping does not drop the original scenarios because each original case remains present. Two mappings are overinclusive (DR-03 and MRC-06) and should identify adjacent additions as supplemental coverage. This is a traceability-quality issue, not loss of original scenario coverage.

- **DTO:** API and Data Model now agree on the single named `MutationRecoveryItem` union, all item lookup states, common fields, attempt/result distinction and owner-scoped response. Security, UX, Screen Specifications, Release Criteria, and Test Strategy refer to the same union and do not publish an alternate DTO.
- **State lifecycle:** API/Data Model define the same intent and attempt states; `NOT_COMMITTED` remains attempt-only; `CLOSED_NOT_COMMITTED` is terminal by default; `RETRYABLE` is conditional on OR-03. UX/security messaging preserves those distinctions.
- **Filters:** API/Data Model/UX agree that unresolved contains all nonterminal states, recent adds retained terminal states inside the inclusive `createdAt >= E - R_recent` boundary, and clock trust failure does not use application time. `R_recent`, retention, cursor policy and queue activation remain unapproved.
- **MRC-02/MRC-03/FSR-01:** exact reservation replay remains separate from business replay; G4 missing-intent rejection is coherent; FSR-01 uses recent for a committed SAVE.
- **Residual case issues:** The matrix’s global full-schema rule is sound, but exact fixture values are not established for most item/list cases. FLT-09’s “may omit” wording is not a single membership oracle. CPY-01/CPY-04 need explicit contract-mode and OR-02 gating in setup to avoid suggesting an unapproved route/copy capability.
- **Readiness:** Corrections correctly state no implementation has been authorized; tracking documents keep OR-08 pending and Phase 7 not authorized. Recommendations must not be interpreted as approvals.

## Owner decisions

Verified against the current owner review and tracking records:

| Decision | State |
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

The recovery ledger/API, retry mode, terminal evidence retention, `R_recent`, filters/cursors, fresh-session queue and copy admission remain proposals. The test-only OR-03-approved retry fixtures in MRC-27/28 do not approve that policy.

## Fixture and evidence integrity

Read-only SHA-256 checks matched the recorded baselines:

| File | SHA-256 | Result |
|---|---|---|
| `docs/OD_R3_OD_R4_CLOCK_READ_RECOVERY_FINAL_CORRECTIONS.md` (31 Milestone 6.24 cases) | `04BDF79C6AF9B46E650BA61B7B7945239CED7C6A6512A8541B7CDCCB515FF6A9` | Match |
| `docs/CONFIGURATION_FINGERPRINT_VECTORS.json` | `52BE1DABAF3D168384017341C74AB2E137AC34F8286E70788623B98E0E4B7565` | Match |
| `docs/CONFIGURATION_FINGERPRINT_INPUT_VECTORS.json` | `27BCB85FA5EE4678E92951DF44B3E74BE150DECEA47DA502CCE18EAEB1997775` | Match |

All 38 positive fingerprint expectations and 17 rejection mappings remain at the recorded bytes. This proves fixture integrity only. The 31 prior cases remain byte-identical. The 91 new/current acceptance cases are documentation-defined and unexecuted; no production canonicalizer, rejection behavior, API, database, browser, or feasibility evidence was obtained.

## Remaining corrections and recommended next step

1. Add a shared, explicit fixture catalogue (or exact fixture values per case) covering owner/project/revision/intent UUIDs, bodies/digests, timestamps, database E, attempt rows, retained records and result projections. Ensure each case asserts exact full DTO data rather than relying on a general “fixture-bound” instruction.
2. Make FLT-09 deterministic by fixing page size, order, initial membership, transition timing and the exact expected subsequent-page, restarted-list, and item-lookup outcomes.
3. Clarify whether CPY-01 runs only under the legacy pre-intent contract and make CPY-04 conditional on the owner-approved copy policy; keep those behaviors proposals until approved.
4. Correct mapping language so MRC-27–31 are labeled as related additional coverage, not replacements for the original rollback MRC-06 scenario.
5. After those documentation changes, run another fresh independent documentation re-audit. Then obtain owner decisions and satisfy feasibility, user-validation, visual-reference, workload, implementation, and release gates separately.

No contracts, cases, fixtures, owner decisions, implementation, or Git state were changed by this audit. No application/runtime/feasibility tests were run. The Git index has no staged entries; no commit or remote was created. **Do not begin OR-08 or Phase 7.**
