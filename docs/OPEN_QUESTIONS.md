# MAKERVERSE Open Questions

**Status:** Product-discovery questions plus architecture/security decisions with explicit status  
**Discovery date:** 2026-12-01  
**Updated:** 2026-12-02

**Consolidated owner decisions:** OD-R1–OD-R4 are **Approved with edits**. OD-R5 local initialization is complete. The remaining questions concern implementation details and evidence. See the [owner decision register](OWNER_DECISIONS_REQUIRED.md).

These questions do not reopen approved product decisions. Resolve them during technical design, prototype evaluation, or user validation. Do not silently choose values that affect supported behavior or acceptance.

## 1. Critical prototype and schedule questions

1. Can deterministic unfold/layout generation for the four approved Paper families produce complete, correctly dimensioned nets with usable tabs and acceptable overlap handling?
2. What numeric geometric tolerances are acceptable for generated solid dimensions, unfolded face dimensions, edge alignment, tab placement, and overlap/collision checks?
3. Which net layouts are supported per family, and how are alternative nets handled? What exact condition makes a generated layout “unreliable” and blocks export?
4. What numeric print-scale tolerance should PDF/SVG exports meet when printed at 100%, and how will physical page size, line placement, and dimensional accuracy be measured?
5. Can the selected PDF/SVG generation approach preserve physical dimensions, line widths, page orientation/margins, and print scale across target browsers and normal print workflows?
6. What work is required to keep model faces, net panels, labels, and assembly-step mapping stable after parameter changes?
7. What focused-hour estimate remains after the geometry and print-export prototypes? The 200–300-hour figure is provisional until then.
8. The user's initial planning assumption is 5–10 focused development hours per week while working full-time, with 5 hours/week as the conservative case. This is not a fixed commitment. Revisit after observing actual availability; do not base the plan on consistently working 15–20 hours/week.

## 2. Paper Studio

**Owner disposition — 2026-12-11:** OD-PAPER-06 resolved the family geometry direction; OD-PAPER-07 approved the complete numeric limits, `mm` unit, profile identities and values, custom stock rules, all profile combinations, and template identities/pins/override fields. User-editable panel adjustments are excluded: faces/panels are generated. No profile rows or template definitions exist yet. Template baseline dimensions remain to be defined before publication. Other questions below concerning tab design, thickness use, multi-sheet splitting, and printable line/file conventions remain open for their separate product/feasibility scope.

1. Which measurement units, minimum/maximum values, defaults, and input precision apply to each model parameter?
2. For triangular prism, which triangle configurations are supported: equilateral only, isosceles, or dimensions constrained by triangle inequalities?
3. Does square pyramid support only a regular square base with vertical apex, or any additional supported geometry?
4. Which net layout is canonical for each family? Is optional whole-panel repositioning required for initial release, or can V1 use automatic placement plus paper size/orientation/margins only?
5. What are default tab width/shape, attachment-edge selection rules, fold/cut line styles, panel-label format, and handling of tabs near corners?
6. Which paper categories and GSM/thickness presets are bundled? Units and valid ranges for custom GSM/thickness?
7. How is paper thickness used in Paper Studio, if at all, versus merely reported? What stock warnings can be stated reliably?
8. How are multi-sheet nets divided, aligned, labeled, and joined, if a supported layout spans sheets?
9. How many template copies can a project print, and how is copy count represented?
10. Which printable line conventions and PDF/SVG page metadata are required?

## 3. Book Studio

1. What are the custom finished-size bounds, units, and defaults for A5/A6 and custom books?
2. What paper size, GSM, and thickness inputs are shared with Paper Studio, and how are thickness units/presets defined?
3. What maximum sheets/signatures per binding configuration are supported? Which page-count/binding combinations are valid within 8–64 pages?
4. What predefined saddle-stitch staple counts/positions are supported, and what tool assumptions are made?
5. What predefined pamphlet-stitch hole counts/patterns are supported? What stitching path and thread-length allowance are calculated?
6. What exact formula/allowance computes spine width and cover dimensions, including paper caliper, compression, and binding allowances? Which assumptions are visible to users?
7. How should imposition handle signatures with blank pages, and which exact placements are displayed?
8. Which tools and non-paper materials appear in each binding's materials list?
9. What do Book validation warnings/errors cover beyond page-count and unsupported binding configurations?
10. What layouts and information must the PDF/SVG sheets include, and what is the page arrangement diagram style?

## 4. Brick Studio

1. What grid/stud unit and physical scale define coordinates and dimensions?
2. Which exact component IDs, sizes, heights, colors, and connection surfaces ship in the initial catalogue? What minimum catalogue is sufficient for the house and other two examples?
3. Which rotation increments are supported (for example, quarter turns), and how are slopes/special pieces represented on the grid?
4. What exact connection rule defines valid vertical stacking and other supported adjacency? Can a component be considered connected through multiple compatible contact points?
5. How are collision, overlap, and disconnected-section states visualized and corrected?
6. How are assembly stages generated deterministically from placements, and what construction ordering assumptions are used?
7. What visual angle/detail appears in each PDF instruction stage? How many components per stage/page?
8. What CSV encoding, delimiter, header names, and representation of unknown inventory are expected?
9. How are colors represented in catalogue search, inventory keys, and exports?

## 5. Shared product and quality questions

1. Which browsers and minimum browser versions are in the supported matrix for desktop and tablets?
2. Which tablet viewport sizes/orientations are required for representative checks?
3. Which commonly used screen reader will be used for the initial representative evaluation, and on which browser/OS combination?
4. What exact no-network/error behavior is required while saving, and how long should local best-effort unsaved state be retained?
5. **Resolved by accepted ADR-004:** on optimistic conflict, retain the local draft and offer reload of the latest revision or preserve the draft as a separate project copy. No automatic/field-level merge is in V1. Verify the recovery behavior in the implementation acceptance flow.
6. What account data and retention/deletion behavior is required when a user deletes a project or account? Account deletion was not included in V1 requirements and should not be assumed.
7. Which hosted password-reset provider and delivery configuration will be used? Local Mailpit setup and synthetic capture were verified.
8. **Resolved:** deletion is an explicit, permanent hard delete in live application storage; there is no trash/recovery flow. Owner approval permits a minimum content-free create/copy receipt to remain for 30 days after deletion, with owner authorization before a replay response. This receipt does not retain project content.
9. What is the exact scope of any generated construction report warning summary?
10. What measurable user-research outcomes should guide post-V1 prioritization? No numeric product or monetization target was set.

## 6. Schedule planning

- Original challenge: 28 calendar days and approximately 65–85 development hours; explicitly judged insufficient for the approved reliable V1.
- Current planning estimate: 200–300 focused hours for constrained three-studio V1; provisional and subject to prototype findings.
- Initial availability assumption: 5–10 focused hours/week, not a commitment. Plan conservatively at 5 hours/week and revisit if actual availability changes.
- Provisional base effort: 200–300 focused hours for the constrained three-studio V1, subject to early Paper geometry/unfolding and print-export prototypes.
- Planning buffer: add 25% (50–75 hours) for learning, debugging, testing, and integration; provisional buffered range is 250–375 hours.
- Calendar estimate from the planning range: approximately 25–75 weeks across 10–5 hours/week, respectively. The conservative 5-hour case is approximately 50–75 weeks (about 12–18 months); 10 hours/week is approximately 25–38 weeks (about 6–9 months). These are planning ranges, not committed dates, and may change after prototypes and observed availability.
- Do not assume 15–20 hours/week or publish a committed finish date before prototype risks and actual availability are revisited.

## 7. Research status

Competitor research is recorded in [COMPETITOR_ANALYSIS.md](COMPETITOR_ANALYSIS.md), checked 2026-12-01. Its findings are discovery research, not validated differentiation claims. User validation is recorded as a prerequisite in [DIFFERENTIATION_HYPOTHESES.md](DIFFERENTIATION_HYPOTHESES.md).

## 8. Architecture, API, security, and operations decisions still open

These are separate from the product scope decisions above. The eight decisions previously pending owner approval are recorded as approved in [OWNER_DECISIONS.md](OWNER_DECISIONS.md). Remaining questions below concern feasibility evidence, production operations, or product inputs; no proposed limit or feasibility result is implied.

### Owner decisions recorded

The owner approved registration verification/lifecycle, the content-free post-deletion receipt, SVG ZIP packaging, password and Argon2id floor policy, session/token settings, revision retention, candidate API limits for feasibility only, and the ASVS scope. Exact values and implementation status are consolidated in [OWNER_DECISIONS.md](OWNER_DECISIONS.md). The revision count cap may remove history newer than 365 days; the API limit candidates are not final production limits.

### Security/product policy and production questions

1. Decide account deletion and account-data retention separately from hard project deletion; define deletion propagation and the user-visible promise.
2. Set backup retention and deletion propagation. Live project deletion does not immediately remove backups.
3. Select hosting provider/topology, TLS termination, trusted forwarded-header policy, secret manager and independent keys for CSRF encryption, rate-limit HMAC, and outbox encryption.
4. Select the hosted SMTP provider and retry and alert ownership. The proposed outbox still needs operational review. Local Mailpit uses its verified digest pin and accepts only synthetic data under the approved local scope.
5. Set security/audit log retention, monitoring alerts, restore procedures, incident-response ownership and acceptable recovery objectives.
6. Approve the local-draft lifetime and explicit logout/account-switch handling on shared devices.

### Contract and feasibility questions

1. Complete the request/response schema for each studio, including allowlisted export options (currently none are product-approved) and exact error fields. Evaluate the provisional request/export limit candidates against actual V1 workflows before selecting production values; the owner has not approved their exact numbers. The typed registration and unsupported-version proposal is in [OWNER_DECISIONS_REQUIRED.md](OWNER_DECISIONS_REQUIRED.md).
2. Review and approve the [canonical fingerprint profile and golden vectors](CONFIGURATION_FINGERPRINT.md). The authoritative storage and transaction draft is in [Data Model](DATA_MODEL.md#od-r4-snapshot-mapping-and-transaction-contract).
3. Finalize which incomplete/invalid values are representable saved drafts versus transport/schema errors. Well-formed configurations that fail construction validation remain saveable; malformed or out-of-contract requests are rejected.
4. Benchmark PostgreSQL counter atomicity, dual-key rotation, cleanup, global-row contention and capacity before accepting ADR-013.
5. Complete Paper, both Book binding, Brick catalogue/placement, export, automatic pending-account cleanup, and custom Spring Security session investigations in [FEASIBILITY_PLAN.md](FEASIBILITY_PLAN.md). No studio is removed or weakened to make a feasibility gate pass.

### Foundation owner decisions

- The exact local images and main-workspace Boot 4.2.0 adoption are recorded in [runtime verification](RUNTIME_PREREQUISITE_VERIFICATION.md).
- OD-R5 local initialization is complete. A clean-checkout run still needs a separate owner-controlled commit. See the [implementation plan](OWNER_DECISION_IMPLEMENTATION_PLAN.md) for technical prerequisites.

### OD-R3 and OD-R4 contract closure

Review the [API](API_SPECIFICATION.md#studio-apis), [relational and transaction design](DATA_MODEL.md#od-r4-snapshot-mapping-and-transaction-contract) and [canonical profile and golden vectors](CONFIGURATION_FINGERPRINT.md) as one package. The approval of direction remains recorded separately. Before implementation or release activation, in dependency order:

1. Review exact public fields, stable status codes, schema-unavailable read fallback, copy provenance and migration preflight. Approve the canonical profile, fixture bytes/digests and their test assertions. Resolve JSONB size/depth limits, exact save receipt TTL, pagination/name search policy and OD-07 transport and workload bounds with evidence.
2. Complete Paper parameter tuples for triangular prism and square pyramid, per-field units/precision/bounds for all four families, approved stock/sheet catalogues, copy and tab rules, and the feasibility decision on panel adjustments. Finalize output coordinates and finding codes from verified behavior.
3. Complete Book custom trim bounds and units, stock/sheet choices, binding rule schemas for both binding families, physical positions, margin and signature assumptions, and instruction/export evidence. No optional print-layout fields are accepted without an approved contract.
4. Complete the Brick grid scale/units and bounds, approved catalogue, distinct colors, connection definitions, rotations, stage and export conventions. Define initial immutable release and show fit to required examples and user needs before activation.
5. Set the initial enabled studio schema/derivation/resource combinations from feasibility. Define reader and rule retention support and obtain a reviewed recovery path if V1 contains metadata-only rows. Do not discard or fabricate historical inputs.
6. Keep separate feasibility, cross-studio user validation, visual-reference approval, full-V1 re-estimation and production implementation authorization gates. Preserve Paper → Book → Brick and the 28-day / 65–85-hour planning baseline.

### Remaining decisions after contract remediation

See the [clock and read recovery decisions](OD_R3_OD_R4_CLOCK_READ_RECOVERY_CORRECTIONS.md#owner-decisions-and-evidence). Clock evidence and bounds, horizon, receipt TTL and retry mode remain open. Do not begin OR-08 before re-audit and all required approvals and separate readiness gates.

The [read, replay and recovery decision matrix](OD_R3_OD_R4_READ_REPLAY_RECOVERY_CORRECTIONS.md#owner-decisions-and-evidence) records pending OR-01/02/03/04/07/08 dependencies. Review clock trust bounds, deadline cap/TTL, retry mode, exact pin admission and rollout verification. No values are approved here.

Use the [6.18 owner decision and evidence matrix](OD_R3_OD_R4_FINAL_TARGETED_CORRECTIONS.md#owner-decisions-and-remaining-gates) for the next review. Unapproved choices include independent copy admission, exact older-pin tuples, immutable deadline/cap and retry policy. H7 production limits remain open.

The [targeted corrections](OD_R3_OD_R4_TARGETED_CORRECTIONS.md) are prepared for a second independent documentation review. OR-01–OR-09 retain their pending, conditional or unauthorized status. Confirm receipt recovery timing, exact older-pin admission and draft behavior with the owner. H7 remains dependent on feasibility evidence, and the 17 rejection cases still require implementation tests.

The [final clock/read/recovery corrections](OD_R3_OD_R4_CLOCK_READ_RECOVERY_FINAL_CORRECTIONS.md) specify safe watermark bootstrap/recovery, promotion limits, saved-read/archive semantics, destination decoder admission, and client evidence for failure. They do not close owner-controlled clock bounds, horizon, TTL, retry, copy/pin, cursor, admission or retention questions. Their acceptance cases require implementation evidence.

The [archive response/recovery corrections](OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_CORRECTIONS.md) and [targeted corrections](OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md) leave OR-01 recovery identity/discovery UX, OR-03 terminal mutation-evidence retention and retry policy, and OR-05 recovery-list filters/cursor policy open. The proposed `R_recent` is an owner-selected finite elapsed duration with an inclusive `createdAt >= E - R_recent` cutoff; no value is approved. Mutation identities remain route-specific (`operationId` for CREATE/COPY, `requestId` for SAVE), with `intentId` as a separate server locator. The proposed server ledger is not an approved schema or API and has no implementation. If no durable record is available after reload, retain **Outcome unknown** and do not infer failure or retry with a new ID.

At the Milestone 6.30 correction point, the [recovery projection and acceptance corrections](OD_R3_OD_R4_RECOVERY_PROJECTION_AND_ACCEPTANCE_CORRECTIONS.md) resolved documentation-level conflicts in reservation replay, MRC-03 gate setup, recovery-state projection, terminal discovery and the 63-case matrix. That version's 86-case matrix and 41-row mapping are preserved as historical documentation. The current state contract and 91-case matrix are specified in the [Milestone 6.32 DTO/lookup/lifecycle corrections](OD_R3_OD_R4_RECOVERY_DTO_LOOKUP_LIFECYCLE_CORRECTIONS.md); both remain unexecuted and pending owner decisions.

At the Milestone 6.32 record, the [DTO/lookup/lifecycle corrections](OD_R3_OD_R4_RECOVERY_DTO_LOOKUP_LIFECYCLE_CORRECTIONS.md) extended the matrix to 91 cases. Milestone 6.34 preserves those IDs and adds gated CPY-10, for 92 current cases; see [fixture and traceability corrections](OD_R3_OD_R4_RECOVERY_FIXTURE_AND_TRACEABILITY_CORRECTIONS.md). The DTO/lookup/lifecycle corrections One `MutationRecoveryItem` union is authoritative; lookup returns any retained PREPARED, IN_PROGRESS, OUTCOME_UNKNOWN, RETRYABLE (only if approved), COMMITTED, or CLOSED_NOT_COMMITTED record, with uniform masked 404 for absent/foreign/expired records. `NOT_COMMITTED` belongs only to an attempt. Retry remains unavailable while OR-03 is pending and prohibited for unresolved intent. OR-01–OR-09 statuses are unchanged; the recovery API remains unapproved and unimplemented.

**Phase 7 / Milestone 7 is NOT READY and has not been authorized to start.** Use OR-01 through OR-09 as the response sheet. The checklist covers all 15 audit findings. Implementation verification remains open.

[Owner review package](OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md) · [Studio feasibility](STUDIO_FEASIBILITY_READINESS.md) · [Independent re-audit checklist](OD_R3_OD_R4_FINAL_REAUDIT_CHECKLIST.md).

The [audit](OD_R3_OD_R4_CONTRACT_AUDIT.md) records original findings. The [remediation plan](OD_R3_OD_R4_REMEDIATION_PLAN.md#finding-dispositions) records the documented resolutions, open decisions and tests.

- Review the [copy recovery matrix and version transition policy](API_SPECIFICATION.md#version-and-resource-transitions), including explicit pin changes, use of operation GET after source deletion and provenance-aware preview/save comparison.
- Set the save receipt TTL and minimum guaranteed retry window. Confirm the bounded expiry and reconciliation behavior in the [data model](DATA_MODEL.md#receipt-reservation-and-expiry). The approved deletion receipt window remains 30 days.
- Review exact search/collation choice, cursor lifetime and key custody, and shared workload limits. Evidence must cover raw/decoded request budgets, parser depth, array counts, numeric lengths, database/generation time and output memory/size.
- Approve the [envelope vectors](CONFIGURATION_FINGERPRINT_VECTORS.json), [raw-input vectors](CONFIGURATION_FINGERPRINT_INPUT_VECTORS.json), and test assertions before authorizing canonicalizer implementation.
- If [V1 preflight](DATA_MODEL.md#migration-and-compatibility) finds no-head, metadata-only or otherwise unrecoverable rows, select a verified recovery or restore path before activation. No owner action is needed to choose lock order or consistent read isolation.
- Complete the Paper, Book and Brick activation inputs above. No exact feasibility-dependent limit or studio behavior was inferred to close H7.

## 9. Scope and schedule guardrails

- V1 target remains the complete approved Paper, Book and Brick scope and their acceptance criteria. The 28-day / 65–85-hour challenge estimate was judged insufficient; do not claim the full V1 fits that estimate.
- The feasibility prototype is a learning stage, not a reduced product release. “Stretch” refers only to unapproved future capabilities; no acceptance criterion is reclassified as stretch.
- Any schedule-driven scope reduction (such as postponing Book/Brick or reducing the four Paper families, either Book binding, or required examples) requires explicit owner approval and an updated PRD, SPEC, product decision and acceptance matrix. The consequences include loss of the approved three-studio product proposition and failure of existing V1 acceptance criteria.

Recovery fixture values are centralized in [RECOVERY_ACCEPTANCE_FIXTURES.md](RECOVERY_ACCEPTANCE_FIXTURES.md); production clock/retention/retry values remain unresolved. Milestone 6.36 retained the 92 prior cases and added CPY-11 (93); the follow-up adds CPY-12 (94 at the Milestone 6.38 baseline) to separate retained from absent/expired operation evidence after a lost acknowledgment. Milestone 6.39 adds FLT-10, for 95 current documentation-defined cases. CPY-04 is unavailable while OR-02 is Pending; CPY-10 is HYPOTHETICAL_TEST_ONLY and cannot establish approval. The original CPY-04 success branch is only conditionally represented and remains unapproved. Milestone 6.38 specifies deterministic cursor claim bytes and synthetic verification fixtures; Milestone 6.39 adds protected concrete-resource binding; live API tests still capture/reuse returned tokens. Production token framing, cryptographic algorithm, key lifecycle, lifetime and activation remain open under OR-05. See [cursor, fixture and traceability corrections](OD_R3_OD_R4_RECOVERY_CURSOR_FIXTURE_COPY_TRACEABILITY_CORRECTIONS.md), [recovery projection follow-up corrections](OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md#acceptance-case-matrix), [Milestone 6.38 corrections](OD_R3_OD_R4_CURSOR_CONTRACT_VERIFICATION_FIXTURE_CORRECTIONS.md), and [Milestone 6.39 concrete-resource corrections](OD_R3_OD_R4_CURSOR_CONCRETE_RESOURCE_BINDING_CORRECTIONS.md). OR-01–OR-09 states remain unchanged.
The Milestone 6.39 correction binds each cursor to its concrete paginated resource, including canonical project ID for project revision lists; same-owner cross-project reuse is rejected after normal authorization with generic `400 VALIDATION_FAILED` at `/cursor`. This is a normative contract correction and deterministic fixture/case addition, not a production cryptography choice or runtime test. See [concrete resource-binding corrections](OD_R3_OD_R4_CURSOR_CONCRETE_RESOURCE_BINDING_CORRECTIONS.md). OR-05 remains Pending for production framing, algorithm, key lifecycle, lifetime and activation.


## Current delegated OR dispositions — 2026-12-04

This dated status supersedes older milestone snapshots in this file; it does not rewrite their historical conclusions. Under explicit owner delegation, OR-01 through OR-05 are resolved at policy/design level. The exact decisions and rationale are authoritative in [DELEGATED_DECISION_RECORD_2026-12-04.md](DELEGATED_DECISION_RECORD_2026-12-04.md): OR-01 recovery ledger/discovery; OR-02 independent target tuple admission (activation remains feasibility-gated); OR-03 five-minute request horizon, ≤100 ms database-time trust bound, 24-hour SAVE receipt, no application retries, unresolved evidence retained, terminal evidence ≥30 days after later transition/receipt expiry, `R_recent=30 days` inclusive by terminal `stateChangedAt`; OR-04 existing canonical profile and fixtures unchanged; OR-05 AES-256-GCM cursor framing, deployment-managed keys, 15-minute lifetime and 90-day rotation/on-compromise revocation.

OR-06 remains Conditional pending actual legacy preflight; OR-07 remains Pending evidence; OR-08 remains Pending an independent detailed-contract review; OR-09 remains Not authorized. The historical Milestone 6.33 hash discrepancy remains a provenance issue: current fixtures agree with the later recorded baseline, but the earlier differing report has not been explained from a trusted historical artifact. No canonicalizer, cursor implementation, database, or security verification evidence follows from these decisions. Phase 7 remains NOT READY.
