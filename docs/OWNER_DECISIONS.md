# MAKERVERSE Owner Decision Register

**Status:** Original owner decisions recorded 2026-12-02; later amendments recorded 2026-12-10, 2026-12-12 and 2026-12-13. OD-17 records the explicit staged Phase 7 authorization dated 2026-12-13. These records preserve each decision's scope and do not imply production deployment or release approval.
**Date:** 2026-12-02
**Scope:** Architecture/security choices and the approved Paper, Book, and Brick V1. Studio scope remains unchanged. The owner separately amended V1 acceptance on 2026-12-10 to use AI-assisted analytical evaluation, synthetic scenarios, automated usability/accessibility checks, and reproducible software verification instead of participant observation; physical performance remains unverified without physical testing and dependent claims must be limited.

This register consolidates the prior unresolved items in [Open Questions](OPEN_QUESTIONS.md), [Architecture Decisions](ARCHITECTURE_DECISIONS.md), and the latest [Architecture Review](ARCHITECTURE_REVIEW.md), and records the owner's approval in this turn. Existing approvals continue to govern: application-managed authentication with Argon2id; immutable project revisions with optimistic concurrency and conflict recovery; bounded configurable revision retention with the latest saved revision reopenable; synchronous on-demand exports provisionally pending feasibility evidence; Spring JDBC with limited versioned JSONB; and confirmed permanent hard deletion of project content. Approval of these records does not establish feasibility results or authorize implementation.

## Delegated OR decision disposition — 2026-12-04

Under the owner's explicit delegated-decision instruction dated 2026-12-04, OR-01 through OR-05 are resolved at the documented policy/design level in [DELEGATED_DECISION_RECORD_2026-12-04.md](DELEGATED_DECISION_RECORD_2026-12-04.md). This entry records delegated decisions; it does not claim separate owner approval or satisfy implementation, security, feasibility, or release evidence.

| ID | Current status | Recorded choice | Still required |
| --- | --- | --- | --- |
| OR-01 | Resolved under delegation | Durable owner-scoped, content-free recovery evidence; `intentId` is a lookup locator, with no new identity while outcome is unresolved. | Recovery store/API implementation, retention operation, security and failure testing. |
| OR-02 | Resolved under delegation | Validate destination compatibility independently; archive-only input cannot create an editable head. | Supported tuples, Paper → Book → Brick feasibility, activation evidence. |
| OR-03 | Resolved under delegation | Immutable deadline (maximum five-minute admission horizon), 100 ms trusted DB time bound, 24-hour SAVE receipt, no application retries, minimum 30-day terminal evidence and inclusive 30-day `R_recent` based on terminal `stateChangedAt`. | Clock, durability, fencing, retention and recovery implementation verification. Existing CREATE/COPY receipt policy remains unchanged. |
| OR-04 | Resolved under delegation | Preserve `MAKERVERSE-CONFIG-CANON-1` and the existing 38 positive / 17 rejection fixtures unchanged. | Production canonicalizer and cross-runtime implementation verification. |
| OR-05 | Resolved under delegation | Versioned AES-256-GCM cursor framing, specified key/nonce/tag/AAD and 15-minute maximum lifetime, with managed keys and 90-day rotation/revocation policy. | Provider and key custody selection, nonce/rotation/revocation evidence, independent security review and activation. |
| OR-06 | Not applicable to current V1 scope | Owner confirmed no external legacy user dataset is in scope for V1; repository migration and upgrade tests remain evidence for the repository's own schema path only. | Reassess if an external legacy dataset enters scope; authorize an isolated preflight before any migration work. No external legacy data migration/testing is claimed. |
| OR-07 | Provisional digital tuples accepted 2026-12-12; production workload evidence pending | The demonstrated Paper, Book and Brick tuples are accepted as provisional digital feasibility bounds only. | Measure production workload, concurrency and admission limits after application/runtime evidence exists. Physical performance remains unverified and claims are limited. |
| OR-08 | Local evidence accepted 2026-12-12; OPEN for deployment prerequisites | The documented local implementation and regression evidence is accepted as local evidence only. | Actual deployed proxy path/CIDRs/header handling/direct-access restrictions and production encryption-key custody/configuration remain outstanding. No independent review, penetration test, or certification is claimed. |
| OR-09 | **APPROVED under OD-17 (2026-12-13)** | Authorize staged Phase 7 V1 implementation WP0–WP6 in local/disposable nonproduction environments, subject to OD-17 exclusions and deployment/release gates. | Complete the authorized sequence and local acceptance; deployment-dependent OR-08 evidence, production clock authority, production deployment and release remain separate gates. |

## Historical scope clarification — Phase 4 / Milestone 7 / Step 7.1 (before OD-17)

At this pre-OD-17 checkpoint, the owner selected **Phase 4 — Parallel full-stack implementation → Milestone 7 — Backend, database and authentication → Step 7.1 — Backend and database implementation** as an execution target. At that time the clarification did not change OR-09 (`Not authorized`) or the separate Phase 7 eligibility/release gate. OD-17 dated 2026-12-13 later approved staged Phase 7 WP0–WP6 implementation in local/disposable nonproduction environments; OD-17 is the current authorization record and does not authorize production deployment or release. The AI-only acceptance decision remains in force; participant observation is not a V1 prerequisite.

## Owner delivery-model amendment — AI-only, 2026-12-10

The owner explicitly established in the 2026-12-10 instruction **“Enforce AI-Only Delivery and Complete Phase 7 Readiness”** that Makerverse is solo-owned and exclusively AI-developed. No independent external human authors, checkers, reviewers, consultants, organizations, physical-test participants, or recruited users will be appointed or contacted. The approved internal verification roles are the owner, ChatGPT/Codex, and automated tooling. This is an owner delivery constraint, not a claim that AI outputs are human-independent.

| Prior disposition or gate | Reconciliation under the AI-only constraint | Assurance boundary |
|---|---|---|
| OA-01 / OR-08 external reviewer appointment and transfer | Superseded as a delivery method. Perform AI-assisted internal security verification and retain findings/evidence in the repository. Do not appoint/contact a human reviewer or call the result independent. OR-08 remains open until the internal review scope is actually completed and its findings are dispositioned. | AI review is internal evidence. It is not independent certification, penetration testing, or a substitute for runtime evidence on unimplemented surfaces. OD-08 requires recorded ASVS applicability/evidence and expressly makes no independent audit/certification requirement. |
| OA-02 reference authors/checkers | Superseded as a human staffing plan. Use distinct, test-only analytical/enumerative oracles and automated invariants that do not derive expected values from candidate outputs. A separate AI calculation path can check stated mathematics. | Record same-effort authorship. Do not call it an independent human reference/checker or claim a formal independent comparison. Physical, product-policy, provenance, and audience-fit claims stay unproven. |
| OA-03 legal/privacy reviewer and participant procedure | No external legal/privacy reviewer or participant recruitment/session will occur. Codex performs a source-grounded data inventory, data-flow and privacy-risk review for implemented V1 surfaces. | This is not legal advice or jurisdictional approval. The later, separate 2026-12-10 AI-only acceptance decision supersedes participant observations as a V1 release prerequisite. `DIFFERENTIATION_HYPOTHESES.md` retains the original studies as inactive historical proposals; market/user hypotheses remain unvalidated and cannot be claimed. |
| OA-04 physical experiment preparation | Remains preparation-only. This AI-only decision does not itself authorize printing/builds or satisfy the separate go/no-go. | Software geometry, pagination, dimensional, and simulation checks cannot prove physical print, material, binding, fold, fit, or build behavior. The corresponding release criteria remain unmet. |
| OA-05 / OR-06 legacy data | Complete source and migration-scope inspection. Do not infer absence of an unprovided external database. | M6.46 proves the tested schema migration paths only; any external legacy data remains unverified until the owner states whether such a source exists or provides an authorized isolated copy. |
| OA-06 / P7-G13 visual review | No external reviewer. Owner visual disposition remains owner-controlled; the existing seven-capture MVR-VIS-01 approval remains bounded and unchanged. | AI comparison can identify mismatches, but cannot create the owner’s MVR-VIS-02 disposition. |

This delivery-model amendment changes the permitted evidence-production method for repository work and rules out external appointments. By itself it did not change product acceptance. The separate owner decision recorded below on 2026-12-10 expressly replaces participant observation as a V1 acceptance prerequisite and limits physical-dependent claims absent physical evidence. Neither decision changes V1 studio scope, physical-experiment authorization, owner visual decisions, or separate OR-09 authorization. No production implementation, physical experiment, participant activity, release, or deployment is authorized by either amendment.

**Progress note (not a decision change):** Codex initiated an AI-assisted internal security scan and source review on 2026-12-10. The scan remains incomplete; no final findings disposition is available. The `OR-08` row above preserves the earlier owner authorization/status wording, while the external-review appointment method is superseded by this delivery-model amendment.

**OR-01–OR-09 status values:** unchanged. **OA-01–OA-06 history:** retained above; this dated amendment governs future execution where it conflicts with prior plans to appoint external people.

These current dispositions supersede earlier OR-status snapshots in this file and linked historical reports; those snapshots remain preserved as history.

## Owner decision — AI-only V1 acceptance model — 2026-12-10

**Decision: APPROVED.** The owner approved revising V1 acceptance to fit the AI-only delivery model. No external participants, recruited users, independent human reviewers, consultants, authors, or checkers will take part in V1 development or validation. Real-user observation is removed as a V1 release prerequisite and replaced by documented AI-assisted analytical evaluation, explicitly synthetic scenarios, automated usability and accessibility checks, and reproducible software verification. Synthetic or AI-assisted output must never be described as participant observation or independent human validation.

The full approved Paper, Book, and Brick scope remains. Each studio must pass measurable digital criteria for geometry/calculation correctness, constraints, generated-output integrity, boundary and invalid cases, and automated regression tests. Physical performance remains unverified unless physically tested. Any capability whose claim depends on unverified physical behavior must be disclosed, restricted, or excluded from V1 claims. This decision does not authorize physical experiments.

Security, privacy, accessibility, data integrity, application correctness, and operational readiness remain mandatory. Codex will record the AI-evaluation method, model/tool version where available, exact synthetic inputs, requirement/test traceability, software/environment versions, commands, outputs, findings, and hashes. AI-generated evidence is internal and must state its limitations. Privacy review of product data processing remains required; no participant research data will be collected. The older participant procedure remains a historical proposal, not an active study plan.

**Separate decisions unchanged:** MVR-VIS-02 disposition, OR-06, OR-08, OR-09, and all other owner decisions retain their own existing status and evidence requirements. This approval does not satisfy or approve them. Phase 7 production implementation remains prohibited until the revised entry criteria pass and separate explicit Phase 7 authorization is recorded.

**Traceability:** The corresponding changes are recorded in [PRD.md](PRD.md) §10–12, [DIFFERENTIATION_HYPOTHESES.md](DIFFERENTIATION_HYPOTHESES.md), [RELEASE_CRITERIA.md](RELEASE_CRITERIA.md), [TEST_STRATEGY.md](TEST_STRATEGY.md), [FEASIBILITY_PLAN.md](FEASIBILITY_PLAN.md), [PHASE_7_ELIGIBILITY_READINESS_ASSESSMENT.md](PHASE_7_ELIGIBILITY_READINESS_ASSESSMENT.md), and [PROJECT_RISK_REGISTER.md](PROJECT_RISK_REGISTER.md). No OR-01–OR-09 value is changed by this acceptance decision.

## Historical owner decisions — external mobilization — 2026-12-10 (execution method superseded by the AI-only amendment above)

## Owner decision — Paper project-creation and persistence path — 2026-12-11

The owner explicitly approved the following bounded Step 7.1 decisions. These do not change OR-01–OR-09, authorize the full Paper workflow, activate a studio capability, or authorize the separate Phase 7.

| ID | Approved decision | Boundary and evidence still required |
|---|---|---|
| OD-PAPER-01 | First proposed supported tuple is `PAPER`, `studioSchemaVersion=1`, `derivationVersion=PAPER-GEOMETRY-NET-1`. The derivation identifier is immutable; changed computation/output semantics require a new identifier. | This reserves the contract identity only. It does not claim an implementation or permit runtime activation. |
| OD-PAPER-02 | An empty initial Paper draft is exactly `{"studio":"PAPER"}`; its first revision is version 1. No family, dimensions, stock, sheet, template, resource pin, or resolved profile snapshot is defaulted or added. | No Paper derivation is run for this empty draft. Other draft values remain explicit user inputs. |
| OD-PAPER-03 | Approve Paper-only relational typed persistence as specified in [DATA_MODEL.md §OD-R4 snapshot mapping](DATA_MODEL.md#od-r4-snapshot-mapping-and-transaction-contract), including Paper subtype, canonical profile/snapshot, resolved profile snapshots, immutable revisions, discriminator/ownership constraints, exact round-trip verification, and one transaction for project, initial revision, subtype, fingerprint, head pointer, and create receipt. | Book/Brick subtype persistence is excluded. Runtime activation requires the OD-PAPER-05 evidence. |
| OD-PAPER-04 | Confirm delegated OR-04 is the required approval for `MAKERVERSE-CONFIG-CANON-1` and the existing protected fingerprint vectors; authorize implementation and verification against them unchanged. | Verify current fixture hashes; do not regenerate or alter expected values. |
| OD-PAPER-05 | Keep runtime activation gated until Paper subtype migration/constraints, canonical bytes/fingerprint, protected-vector tests, atomic persistence, ownership/rollback, recovery/reconciliation, resource compatibility, required security checks, and PostgreSQL integration tests pass. | Cursor-backed project listing additionally remains blocked on OR-05 key-provider selection, configuration, and activation evidence. No Book/Brick, full Paper workflows, separate Phase 7, or OR-09 change is approved. |

Approval provenance is the owner's explicit instruction dated 2026-12-11. This records the owner decision only; it does not assert implementation evidence, a signature, or external approval.

## OD-PAPER-06 — Owner-approved Paper SAVE V1 contract direction — 2026-12-11

The owner approved the Paper input-contract direction below for internal SAVE contract work. This supplements OD-PAPER-01–05 and does not revise or waive any of them. It does not authorize SAVE implementation, runtime activation, Phase 7, or release.

| Decision | Approved direction | Boundary |
|---|---|---|
| Paper families | Cuboid (including square prism): `width`, `depth`, `height`; Triangular Prism: side lengths `a`, `b`, `c` plus prism `length`, enforcing strict triangle inequalities; Square Pyramid: regular square base with centered vertical apex, using `baseEdge` and vertical `height`; Cube: `edge`. | The four families only. Other proposed families remain deferred and unsupported. |
| Measurement unit | `mm` is the shared V1 geometry unit. | No automatic conversion or alternate input unit. Numeric min/max, precision and token length remain unresolved. |
| Editing model | Parameter-based inputs generate faces and panels. Independent face/panel movement, rotation, removal and reshaping are excluded. | Layout, tabs, markings and other derived structures remain generated outputs. |
| Resources | Profiles, templates and other resources must be explicitly defined, versioned and pinned. | No implicit defaults or invented catalog entries. Exact resource IDs, versions and compatible combinations remain unresolved. |

The exact empty draft, `PAPER/1` identity, immutable derivation `PAPER-GEOMETRY-NET-1`, canonicalization profile/fixtures, typed persistence scope, and OD-PAPER-05 runtime gate remain as previously approved. Approval provenance is the owner's explicit instruction dated 2026-12-11; this record does not claim implementation or test evidence.

## OD-PAPER-07 — Complete Paper SAVE V1 input contract — 2026-12-11

**Status: APPROVED.** The owner explicitly approved the complete Paper SAVE V1 input-contract package in the instruction dated 2026-12-11. This supplements OD-PAPER-01–06 and resolves their then-open geometry/numeric/resource items; it preserves all earlier decisions and does not amend OD-PAPER-05, OR-05, OR-09, or Phase 7 authorization. It does not activate Paper runtime.

| Area | Approved decision | Implementation boundary |
|---|---|---|
| Geometry | Cuboid (including square prism): `width`, `depth`, `height`; Triangular Prism: general triangular base `a`, `b`, `c` plus prism `length`, enforcing `a+b>c`, `a+c>b`, `b+c>a`; Square Pyramid: regular square base with centered vertical apex, `baseEdge` and vertical `height`; Cube: `edge`. Shared geometry unit is `mm`. | Geometry fields are measurements represented by decimal strings. Faces/panels are generated. Independent movement, rotation, removal, and reshaping are excluded. Only these four families are supported. |
| Numeric limits | Geometry `1.0–10,000.0 mm`, precision `0.1 mm`; maximum 16 ASCII characters per decimal token. Custom sheet dimensions `1.0–1,200.0 mm`; margins `0–100 mm`; custom stock `20–500 g/m²`; optional custom stock thickness `0.01–5.00 mm`; copies integer `1–100`. Measurements use decimal strings and approved canonical normalization. | Strict triangle inequalities use exact decimal arithmetic. Malformed or geometrically impossible input is rejected. |
| MATERIAL profiles | Create immutable version 1 resources: `PAPER_OFFICE_80` at `80 g/m²`, with thickness unspecified/unknown; `PAPER_CARD_160` at `160 g/m²`, thickness `0.20 mm`; `PAPER_CARD_250` at `250 g/m²`, thickness `0.30 mm`. | Approved definitions do not mean database rows already exist. Unknown office-paper thickness must remain unknown; do not fill a value. |
| SHEET profiles | Create immutable version 1 resources: `ISO_A4` `210 × 297 mm` and `ISO_A3` `297 × 420 mm`, each supporting PORTRAIT and LANDSCAPE. | Approved definitions do not mean database rows already exist. |
| Custom stock and compatibility | Custom stock requires `category` (`PAPER` or `CARD`) and `gsm`; `name` and thickness are optional. All three MATERIAL profiles may be combined with both SHEET profiles across all four supported families. Actual fit is determined from generated layout. | A valid editable configuration that does not fit remains savable with a blocking layout finding; export is blocked until resolved. Zero printable area is a blocking finding and does not discard the draft. Malformed or geometrically impossible input is rejected. No silent resource selection or substitution. |
| Templates | Create immutable v1 identities: `PAPER_CUBE_STARTER` → Cube; `PAPER_CUBOID_BOX` → Cuboid; `PAPER_TRIANGULAR_PRISM` → Triangular Prism; `PAPER_SQUARE_PYRAMID` → Square Pyramid. Each pins `PAPER_CARD_160` v1 and `ISO_A3` v1. Overrides are limited to the family dimension fields. | No baseline dimensions are approved. Define them before instantiating or offering these templates. Template selection is never mandatory for ordinary SAVE. |

The V6 profile tables currently have no seeded Paper profile rows, and no immutable Paper template definitions are present. This is an implementation status, not a change to the approved definitions above. Baseline dimensions are the only unresolved template content; no profile IDs, compatibility combinations, numeric bounds, or geometry choices remain pending owner approval. Approval provenance is this owner's explicit instruction dated 2026-12-11; it asserts no implementation, migration, test, or runtime evidence.

## OD-PAPER-08 — Paper Layout-Fit V1 — 2026-12-11

**Status: APPROVED.** The owner approved deterministic V1 layout generation and single-sheet fit assessment in the instruction dated 2026-12-11. This supplements OD-PAPER-01–07 and does not amend OD-PAPER-05, OR-05, OR-09, or Phase 7 authorization. It does not activate Paper runtime.

| Area | Approved decision | Implementation boundary |
|---|---|---|
| Families and topology | Generate connected 2D nets for Cube, Cuboid, Triangular Prism and Square Pyramid. Cube/Cuboid use a cross-style net; Triangular Prism uses a three-rectangle strip with the two triangular end faces attached; Square Pyramid uses a square base with four triangular sides. | Use fixed, documented topology and seam assignment for each family. Generate all faces from saved parameters. |
| Tabs | Generate joining tabs as part of the net; fixed tab width is 8 mm. | Tab polygons may not overlap faces or other tabs. Invalid geometry or generated nets are rejected. No physical strength/material-performance simulation. |
| Fit | Single-sheet only, respecting configured margins; portrait and landscape are supported. Whole-net 90-degree rotation is permitted. | Check complete polygons including tabs against the printable boundary. No independent face rotation and no automatic multi-sheet splitting or joining. |
| Findings and persistence | Valid but non-fitting configurations remain saveable with blocking `LAYOUT_DOES_NOT_FIT`; zero or negative printable area returns `ZERO_PRINTABLE_AREA`. Assessment is deterministic and reproducible on readback. | Do not alter saved dimensions to force a fit. Export remains blocked by blocking findings. |

The fixed seam/tab assignment and exact deterministic topology are implementation details to document in the layout algorithm record. Approval provenance is this owner's explicit instruction dated 2026-12-11; it asserts no implementation or verification evidence. All pre-existing authorization and runtime gates remain unchanged.

The owner explicitly selected the following dispositions in the instruction dated 2026-12-10. These decisions update mobilization authorization and sequencing only. They do not appoint unnamed people, establish external evidence, authorize physical experiments, authorize participant contact, authorize production implementation, or grant Phase 7/OR-09 approval.

| Action | Owner disposition | Conditions and evidence boundary |
|---|---|---|
| OA-01 / OR-08 | **AUTHORIZED — bounded independent security-review initiation and controlled sharing of MVR-EXT-SEC-001 v1.4.** | Transfer/review only after a qualified independent reviewer is appointed, qualifications and conflicts are verified, and the reviewer acknowledges the exact package hash. OR-08 execution remains NOT STARTED until then; no production implementation or release follows from this authorization. |
| OA-02 | **PROCEED — independent Paper, Book, and Brick reference authors, separate checkers, and Brick catalogue-provenance role.** | Names and appointments remain unassigned. Authoring may proceed in parallel; a checker is distinct from its author and waits for an accepted, frozen, hash-verified reference. Formal feasibility acceptance remains Paper → Book → Brick. |
| OA-03 | **PROCEED — appoint a qualified independent legal/privacy reviewer.** | The reviewer assesses the proposal. Recruitment, personal-data collection, and participant sessions remain prohibited until review and required owner approval of the procedure. |
| OA-04 | **AUTHORIZED — preparation only for physical feasibility.** | Actual experiments require accepted reference inputs, named qualified roles, completed safety preflight, and a separate recorded go/no-go. No experiment is authorized now. |
| OA-05 / OR-06 | **INVESTIGATE legacy-data applicability.** | Repository filename inventory found only migration SQL and no legacy dump/backup; this does not establish that no affected external database exists. Identify the data custodian and obtain verifiable scope evidence. OR-06 remains Conditional until applicability and disposition requirements are met. |
| OA-06 / P7-G13 | **OPTION B SELECTED.** Clearly labeled design references for not-yet-implemented screens/states may be considered before Phase 7 entry. | MVR-VIS-02 v1.0 is prepared and hash-pinned for owner disposition. It is design intent, never product/implementation evidence. Actual implemented-state visual review remains mandatory before release. MVR-VIS-01 v1.0 and its seven approved captures are unchanged. P7-G13 remains partial until the owner dispositions the exact MVR-VIS-02 manifest. |

**Decision consequences:** OR-01–OR-07 are otherwise unchanged; OR-08 is authorized to begin only when the conditions above are met, not completed or approved; OR-09 remains **Not authorized**. Phase 7 remains **NOT READY**.

## Decision summary

| ID | Exact decision | Recommendation | Feasibility experiments | Implementation | Production readiness |
|---|---|---|---|---|---|
| OD-01 | Registration acknowledgement and verification lifecycle | **Approved:** uniform `202`; verification before session; 24-hour token; 7-day pending-account expiry; rate-limited resend and automatic cleanup | Does not block studio experiments | Auth/API lifecycle is settled for planning | SMTP and delivery operations still block hosted readiness |
| OD-02 | Create/copy operation receipts | **Approved:** content-free receipt; 30-day retention; matching replay returns `410 PROJECT_ID_RETIRED`, subject to authorization | Does not block studio experiments | Replay and delete contract is settled for planning | Cleanup/privacy notice must be ready |
| OD-03 | Multi-sheet SVG response | **Approved:** ZIP containing one SVG per sheet and a manifest | Packaging may be feasibility-tested | Download contract is settled for planning | No separate production dependency |
| OD-04 | Password policy and Argon2id cost | **Approved:** 15–128 Unicode code points, 1,024-byte maximum, Argon2id floor 19 MiB / 2 / 1; benchmark final parameters | Candidate hash benchmarks can proceed | Provider/cost selection remains benchmark-gated | Hosting capacity must confirm the choice |
| OD-05 | Session lifetime, concurrency and token parameters | **Approved:** 60-minute idle, 24-hour absolute, concurrent devices, 256-bit session/CSRF tokens, 30-minute pre-auth/reset tokens | Session integration spike may proceed | Session contract is settled; integration remains a feasibility gate | Key custody, cookie/TLS/proxy configuration required |
| OD-06 | Revision age/count and historical derived-output horizon | **Approved:** up to 365 days or 100 revisions, whichever limit is reached first; daily cleanup; exact pinned resources for every retained revision | Does not block geometry experiments | Retention contract is settled for planning | Operations must support cleanup and resource compatibility |
| OD-07 | API pagination, request and export limits | **Approved:** evaluate candidate limits against actual workflows; the specific numeric values below are not owner-validated or approved | Benchmark candidates against actual V1 workflows | Blocks final production values, not feasibility or API contract drafting | Capacity must be proven on selected deployment |
| OD-08 | OWASP ASVS verification scope | **Approved:** ASVS 5.0.0 Level 1 application-wide plus targeted Level 2 checks; no claim without evidence | Does not block studio experiments | Sets security acceptance/verification plan | Verification evidence required before release; no certification claim |

## OD-01 — Registration and email verification

**Owner decision: APPROVED.** The selected registration lifecycle is the uniform acknowledgement and email-verification flow below, including pending-account expiry and resend behavior.

**Owner decision: APPROVED.** Return the same `202 Accepted` status and response body for new, pending, and already-active email addresses. For a new address, create a pending account and send a one-use verification link. Do not create an authenticated session until a successful verification POST. Give the verification token a 24-hour lifetime; expire pending accounts after 7 days and clean expired accounts automatically; allow a rate-limited resend that invalidates earlier tokens. GET requests must not consume tokens. Email delivery implementation remains a separate design/operations item.

**Alternatives and consequences:**

- **Uniform `202` without verification:** avoids direct registration enumeration and avoids a new activation step, but duplicate-address behavior and account ownership proof need a separate definition.
- **Immediate registration with distinct `201`/`409`:** simplest lifecycle, but reveals whether an address has an account.
- **Uniform response plus verification (recommended):** reduces enumeration and verifies address control, at the cost of email delivery, pending-account cleanup, support/resend handling, and an additional step before first use.

**Blocks:** Studio feasibility work: no. The registration/API contract is settled for planning; implementation still requires separate implementation authorization and a workable email-delivery path. Hosted production: email sender, deliverability, retry/alert ownership and account cleanup must be configured.

**Affected documents/contracts:** PRD and SPEC registration acceptance criteria; API `POST /auth/registrations`, verification and resend routes, statuses and error bodies; `app_user`, verification-token and email-outbox model; security and rate-limit policy; ADR-014/015; local and hosted email operations.

## OD-02 — Operation receipts after project deletion

**Owner decision: APPROVED.** A minimum content-free create/copy receipt may survive permanent deletion for the 30-day post-deletion window described below.

**Owner decision: APPROVED.** Retain content-free create/copy receipts for 30 days and remove them in bounded cleanup. A receipt may contain only the owner identifier required to authorize and scope the replay, operation kind/ID, opaque result project ID, request hash, and timestamps. It must contain no project content, source project ID, project name, email, IP address, or unnecessary personal information. A matching replay during the retention window returns `410 PROJECT_ID_RETIRED`, never recreates the deleted project, and is authorized against the authenticated owner before returning any result. Project content and revisions remain hard-deleted. The deletion confirmation must disclose this limited metadata retention.

**Alternatives and consequences:**

- **Delete the receipt with the project:** strongest deletion semantics and simplest retention story, but a delayed retry may be mistaken for a new create/copy operation unless clients reconcile before deletion and stop retrying after deletion.
- **Retain for a shorter/longer approved period (recommended 30 days):** protects against delayed replay while retaining only opaque metadata; creates a defined exception to immediate metadata deletion and requires a clear notice and cleanup guarantee.
- **Retain receipts indefinitely:** strongest replay defense but disproportionate metadata retention; not recommended.

**Blocks:** Geometry/auth feasibility: no. Project create/copy/delete implementation and API replay semantics: yes. Production readiness: cleanup, deletion notice and retention monitoring must be defined.

**Affected documents/contracts:** DATA_MODEL receipt fields, expiry and cleanup; API replay and deletion responses; project deletion confirmation text; ADR-004/009; retention and privacy policy. The already-approved hard deletion of project content and revisions remains unchanged under every option.

## OD-03 — Multi-sheet SVG delivery

**Owner decision: APPROVED.** Multi-sheet Paper and Book SVG exports use the ZIP response contract below.

**Owner decision: APPROVED.** Return `application/zip` for every Paper/Book SVG export request. Use deterministic safe ASCII filenames `makerverse-{studio-lowercase}-{projectId-lowercase}-r{revisionVersion}-sheet-{sheetIndex:03}.svg`, with indexes starting at `001`; name the archive `makerverse-{studio-lowercase}-{projectId-lowercase}-r{revisionVersion}.zip`. Do not include the user-supplied project name in paths or filenames. Include `manifest.json` with `formatVersion` (integer `1`), `studio`, `projectId`, `revisionVersion`, `unit`, and a `sheets` array ordered by sheet index. Each sheet entry contains `index`, `filename`, `width`, `height` (canonical decimal strings), and `unit`. Generate and validate the complete ZIP before sending success headers.

**Alternatives and consequences:**

- **Composite SVG:** one file, but multi-page print behavior varies among viewers and print workflows.
- **Multiple separate downloads:** standard SVG files, but browser handling is inconsistent and users must reconcile the sheet order.
- **ZIP (recommended):** stable multi-file contract and complete sheet set; requires users to extract an archive, including for a one-sheet design.

**Blocks:** Feasibility may test ZIP generation now. Final SVG API and frontend download implementation: yes. Production: no additional service is required; export bounds still need to pass feasibility.

**Affected documents/contracts:** API content type, filename and error behavior; ARCHITECTURE export flow; FEASIBILITY_PLAN; ADR-016; UI download naming/help text. PDF and CSV contracts are unaffected.

## OD-04 — Password policy and Argon2id

**Owner decision: APPROVED.** Password bounds and the Argon2id floor are fixed as stated below; provider and final cost are selected through deployment benchmarking.

**Owner decision: APPROVED.** Passwords are 15–128 Unicode code points and at most 1,024 UTF-8 bytes; enforce both bounds and never trim, normalize, or silently truncate. Count Unicode code points on the exact decoded input sequence and measure its UTF-8 byte length. Reject malformed Unicode input. Distinct normalization forms remain distinct passwords; registration, login, password change and reset must apply the same rule. Argon2id has a floor of 19 MiB memory, 2 iterations, and parallelism 1. On the selected runtime/provider, benchmark higher costs under expected concurrent authentication load and use the highest practical setting that meets the deployment latency and memory budget. Store self-describing parameters and upgrade hashes after successful authentication. Final provider and cost tuple remain benchmark-gated.

**Alternatives and consequences:**

- **Lower floor:** reduces CPU/memory pressure but weakens resistance to offline guessing; not recommended without a documented security rationale.
- **Fixed higher tuple now:** may improve resistance but risks login latency, memory exhaustion, or denial of service on the eventual host.
- **Benchmark-based floor and selection (recommended):** preserves a security minimum while binding the final cost to measured hosting capacity. OWASP currently lists the stated tuple as its Argon2id minimum recommendation; the final configuration still requires implementation benchmarking. [OWASP Password Storage Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html)

**Blocks:** Candidate local benchmarks: no. Authentication implementation: yes, until provider and operational budget are recorded. Production: selected host must sustain the benchmark at expected concurrency.

**Affected documents/contracts:** SECURITY_DESIGN password policy, encoder/provider and capacity budget; API registration/change/reset validation; TECH_STACK dependency decision (including whether Bouncy Castle is needed); ADR-006 and security verification plan.

## OD-05 — Session lifetime, concurrency and token parameters

**Owner decision: APPROVED.** Session deadlines, concurrency, token entropy and pre-authentication/reset token lifetimes are fixed as stated below.

**Owner decision: APPROVED.** Set 60-minute idle and 24-hour absolute server-side deadlines; allow concurrent sessions on multiple devices without an arbitrary V1 cap. Generate 256-bit cryptographically secure random opaque session and CSRF tokens. Use the existing `__Host-MAKERSESSION` secure, HttpOnly, SameSite cookie with no persistent browser expiry; store only a session-token hash, enforce both deadlines and credential version on each protected request, rotate at login/password change, revoke on logout, and revoke all sessions after password reset. Use a 30-minute pre-authentication cookie/session lifetime and a 30-minute single-use password-reset token lifetime. Refresh pre-authentication only through explicit bootstrap. Keep CSRF and exact-Origin checks on unsafe requests. Verification-token lifetime is 24 hours under OD-01.

**Alternatives and consequences:**

- **Shorter lifetimes or single-session enforcement:** reduces exposure after token theft but increases reauthentication and can disrupt cross-device project use.
- **Longer deadlines or a large session cap:** improves convenience but extends stolen-session exposure and increases state retention.
- **Approved values:** balance ordinary work with bounded theft exposure and preserve the approved across-device workflow; cryptographic randomness, cookie handling and deployment configuration still require implementation verification.

**Blocks:** The custom Spring Security integration spike may proceed with the approved values. Implementation remains subject to separate implementation authorization and an integration feasibility check. Production: requires TLS, trusted proxy, cookie-domain/origin and key-rotation configuration.

**Affected documents/contracts:** SECURITY_DESIGN session/CSRF/reset policy; API CSRF bootstrap, login, logout, password-change/reset response behavior; DATA_MODEL `auth_session`, `pre_auth_session`, and `password_reset_token`; ADR-006; TECH_STACK and session verification criteria.

## OD-06 — Revision retention and compatibility horizon

**Owner decision: APPROVED WITH REPLACEMENT.** Revision age/count, cleanup cadence and pinned-resource compatibility follow the bounded policy below.

**Existing approved requirement:** Revisions are immutable; optimistic conflicts preserve the user’s draft and offer reload or separate-copy recovery; retention is bounded/configurable; cleanup never removes the current revision; the latest successfully saved revision must always reopen. These requirements are accepted and are not reopened here.

**Owner decision: APPROVED WITH REPLACEMENT.** Retain revisions for up to 365 days and a maximum of 100 revisions per project; whichever limit is reached first permits pruning. Run cleanup daily. Enforce the 100-revision maximum when appending a new revision by pruning the oldest non-current revision in the same transaction; the daily task prunes revisions past the age limit in bounded batches. The current revision is never removed. Preserve exact schema, derivation, template, profile, binding and catalogue resources for every retained revision. Never silently substitute newer rules.

**Alternatives and consequences:**

- **Shorter age/fewer revisions:** lowers database and compatibility costs but shortens recovery history.
- **Longer/unbounded retention:** improves historical access but increases storage, upgrade and data-retention burden; unbounded history conflicts with the approved bounded policy.
- **Recommended bounded horizon:** creates a clear operational commitment and predictable cleanup, at the cost of retaining versioned resources and supporting older revisions for up to one year.

**Blocks:** Studio geometry experiments: no. Persistence implementation and compatibility contracts: yes, because values and resource horizon affect pruning and derivation behavior. Production: cleanup monitoring and storage capacity must be established.

**Affected documents/contracts:** DATA_MODEL revision policy and indexes; API revision listing/reopen/derived-output availability; ARCHITECTURE lifecycle; ADR-004; retention cleanup operations. The 365-day/100-revision/daily policy is approved; exact scheduler operations, monitoring and capacity remain implementation planning.

## OD-07 — API pagination and resource limits

**Decision recorded:** Approve feasibility evaluation of candidate pagination, request/body, placement and export bounds; exact values remain unapproved.

**Owner decision: APPROVED FOR FEASIBILITY EVALUATION ONLY.** Test candidate limits against actual approved Paper, Book, and Brick workflows. The owner explicitly could not validate the exact numerical values below, so they are not approved limits. Increase any candidate that restricts approved V1 functionality. Do not treat any candidate as a final production limit until feasibility testing and deployment-capacity evidence establish its suitability. Candidate values to include in evaluation:

- Project/revision list pagination: default 20, maximum 100 per page.
- JSON request body: maximum 2 MiB; individual studio configuration: maximum 1 MiB; reject oversized payloads before JSON parsing/domain processing.
- Brick design: maximum 2,000 placements per revision as a candidate cap; preserve the full approved editing/validation behavior within that range.
- Synchronous export candidate bounds: completed artifact at most 50 MiB, generation deadline 30 seconds, at most two concurrent exports per application instance, peak RSS below 70% of container memory at those bounds.
- Keep endpoint rate limits, page-count rules, and supported geometry bounds independently enforced; these caps do not replace studio validation.

Evaluation of pagination, body/configuration, placement and export limits is authorized. The specific numeric values above remain unvalidated proposals, not approved limits or new product constraints.

**Alternatives and consequences:**

- **Lower caps:** reduce memory/CPU risk but may block legitimate supported designs or required examples.
- **Higher or no caps:** preserve more headroom for users but risk resource exhaustion and unreliable synchronous exports.
- **Recommended candidate bounds:** provide measurable test conditions while retaining every approved workflow; reject or increase any bound that would weaken product acceptance.

**Blocks:** Benchmarks may run against candidates. Final API/validation implementation: yes, once workload and failure responses are fixed. Production: deployment-sized capacity testing must pass and limits must align with reverse proxy/container limits.

**Affected documents/contracts:** API pagination parameters, `413`/`429`/timeout errors and export behavior; DATA_MODEL JSONB/request size boundaries; SECURITY_DESIGN abuse/resource controls; FEASIBILITY_PLAN thresholds; deployment/runtime configuration. No export `options` field is approved by this decision.

## OD-08 — OWASP ASVS verification scope



**Owner decision: APPROVED.** Use OWASP ASVS 5.0.0 as the baseline: verify all applicable Level 1 requirements across the application, plus targeted Level 2 checks for authentication, sessions, access control, cryptography and APIs. Record applicability and evidence in a verification matrix. Make no certification or compliance claim without corresponding verification evidence. OWASP identifies 5.0.0 as the stable release. [OWASP ASVS](https://asvs.owasp.org/)

**Alternatives and consequences:**

- **Level 1 only:** smaller verification effort, but less scrutiny of the account, session and private-project controls most relevant to V1.
- **Full Level 2:** stronger coverage but materially more verification effort and likely specialist review.
- **Recommended Level 1 plus targeted Level 2:** a bounded release baseline focused on the highest-risk features; requires a documented control selection and does not imply external certification.

**Blocks:** Studio feasibility experiments: no. The accepted scope sets security verification requirements for planning. Verification evidence blocks production release; no independent audit or certification requirement was approved.

**Affected documents/contracts:** SECURITY_DESIGN verification section; TECH_STACK test/security tool policy; ARCHITECTURE_REVIEW readiness; release acceptance and evidence records. The scope is approved; no certification or compliance claim is authorized without recorded verification evidence.

## Owner decisions — digital studio feasibility and local security evidence — 2026-12-12

The owner explicitly approved the following dispositions in the instruction dated 2026-12-12. They accept bounded digital evidence and candidate rules only; they do not change product contracts beyond the stated provisional Book software rules, authorize physical experiments, production deployment, Paper runtime activation, or Phase 7.

| ID | Approved decision | Boundary and evidence still required |
|---|---|---|
| OD-09 — F-01 analytical references | Accept AI-generated, specification-derived analytical reference cases for digital Paper feasibility only. | This is internal AI-assisted software evidence, not independent human validation. Physical print/fold/build behavior remains unverified; dependent claims must be limited, disclosed, or excluded. |
| OD-10 — F-02 Book candidate rules | Approve the documented Book candidates as provisional V1 software rules: explicit blank slots; candidate stock/material assumptions; cover/spine calculations; candidate binding marks; and candidate thread estimates. | Preserve their provisional software status and exact documented formulas/values. Do not claim material suitability or physical binding performance. |
| OD-11 — F-03 Brick synthetic feasibility tuple | Approve `T10-GENERIC-CANDIDATE-1` and the house, bridge, and tower examples for synthetic digital feasibility only. | No claim of real-part compatibility, commercial provenance, availability, supply, physical fit, or assembly. |
| OD-12 — OR-07 provisional tuples | Accept the demonstrated Paper, Book, and Brick tuples as provisional digital feasibility bounds. | Defer production workload, concurrency, capacity, and admission-limit decisions until application/runtime evidence exists. OD-07 numerical candidates remain evaluation candidates, not approved production limits. |
| OD-13 — OR-08 local evidence disposition | Accept the documented local implementation and regression evidence as local evidence only. | OR-08 remains OPEN pending deployment proxy-path evidence and production encryption-key custody/configuration. No production readiness, independent security assurance, penetration test, or certification is implied. |

These approvals do not amend OD-PAPER-01–08, physical-experiment authorization, OR-05 cursor-provider requirements, OD-PAPER-05 runtime activation, OR-09, or any production infrastructure gate. OR-09 remains **Not authorized**; Phase 7 remains **NOT READY**.

## Owner decisions — MVR-VIS-02, OR-06 and V1 estimate — 2026-12-13

The owner explicitly approved the following decisions in the instruction dated 2026-12-13. These decisions update the stated dispositions only; they do not authorize Phase 7 implementation or production readiness.

| ID | Approved decision | Boundary and evidence still required |
|---|---|---|
| OD-14 — MVR-VIS-02 v1.0 | **APPROVED** as V1 design intent for the exact package with manifest SHA-256 `4247e5f386955f16a9acc73b6207d6a0424bf7ed11a9fe17c92819d9c4bf4d3e`. | Design intent does not establish implementation correctness. Implemented-state visual review remains required at the applicable acceptance/release stage. This is not Phase 7 authorization. |
| OD-15 — OR-06 V1 applicability | **NOT APPLICABLE TO V1.** The owner confirms no external legacy user dataset is in scope for the currently approved V1. | Repository migrations/upgrades remain valid evidence only for the repository's migration path. Do not claim external legacy data was migrated or tested. If such a dataset enters scope later, reassess OR-06 and authorize an applicable isolated preflight before migration work. |
| OD-16 — Full V1 planning estimate | **ACCEPTED** as the provisional V1 planning baseline: 200–300 focused implementation hours plus 25% contingency, totaling 250–375 hours; indicative duration 12–23 weeks at 65–85 focused hours per 28-day period. | This is not a delivery commitment. Reforecast if implementation evidence materially changes the assumptions; do not reduce approved V1 scope by implication. |

OD-14 does not approve product implementation, and OD-15 does not establish global absence of external datasets. OD-16 does not guarantee the stated duration. OR-09 remains **Not authorized**; Phase 7 remains **NOT READY**.

## OD-17 — OR-09 staged Phase 7 V1 implementation authorization — 2026-12-13

**Owner decision: APPROVED.** The owner explicitly authorized the staged Phase 7 V1 implementation sequence WP0–WP6, with autonomous selection, implementation, PowerShell verification, testing, debugging, correction and documentation, limited to local and disposable nonproduction environments. Work proceeds in dependency order: WP0 authentication/session workflows; WP1 projects/revisions/recovery; WP2 Paper; WP3 Book; WP4 Brick; WP5 cross-studio workflows; WP6 security, privacy, operations and acceptance. Use the latest readiness proposal and mobilization plan for sequencing and acceptance criteria.

**Deployment, release and capability boundaries:**

- OR-08 remains **OPEN**. Actual trusted proxy CIDRs, canonical-header stripping/overwrite, direct-access restrictions, deployed request path, and production encryption-key custody/configuration are hard prerequisites before production deployment/activation.
- Keep the production database clock **FENCED**. No production infrastructure provisioning, production deployment, or release is authorized. Production deployment and release each require separate explicit owner approval.
- Defer OR-07 production workload, concurrency and admission-limit decisions until integrated application/runtime evidence exists; do not infer production capacity from feasibility runs.
- COPY is excluded. Cursor-backed listing remains excluded until OR-05 conditions are satisfied. Templates remain excluded until approved baselines are defined and authorized.
- Paper runtime and public Paper endpoints remain excluded until every OD-PAPER-05 condition is demonstrably satisfied and separately authorized.
- Account deletion remains excluded pending a separate owner policy. Physical experiments remain unauthorized.
- Do not claim production readiness, independent security certification, penetration testing, physical validation, or production capacity from local evidence.

This decision authorizes only the stated local/disposable nonproduction Phase 7 work. It does not close OR-08, change any technical contract or protected fixture, authorize separately gated capabilities, or approve production deployment/release.

## OD-18 — Decouple Book and Brick implementation from the Paper runtime gate — 2026-12-13

**Owner decision: APPROVED.** Under OR-09 and OD-17, revise only the Phase 7 dependency order for WP09 Book and WP10 Brick:

- WP09 Book may proceed in local/disposable nonproduction environments without WP08 Paper runtime activation or closure of OD-PAPER-05. Book must use studio-independent shared platform capabilities or its own private domain implementation and must not depend on, activate, expose, or indirectly invoke the gated Paper runtime.
- WP10 Brick may proceed after WP09 Book is completed and verified, without Paper runtime activation, under the same local/disposable and studio-isolation constraints.
- This decision changes no other package dependency or owner-approved technical contract. Preserve Book rules under OD-10 and Brick synthetic digital feasibility scope under OD-11.
- No public project APIs, OR-05 cursor-backed listing, unapproved templates or suggestions, production clock activation, production provisioning, deployment, or release is authorized. Preserve all existing ownership, security, retention, and recovery controls. Physical validation and real-part/supply claims remain excluded.

OR-05 and OR-08 remain **OPEN**; OD-PAPER-05 remains **NOT SATISFIED**; the production database clock remains **FENCED**. This decision authorizes only the stated local/disposable implementation and tests. It does not authorize Paper runtime, production deployment, or release.

## OD-19 — Conservative Book V1 scope dispositions — 2026-12-13

**Owner decision: APPROVED.** The owner approved the following six conservative WP09 Book dispositions. This decision preserves OD-10's provisional calculation rules and OD-18's dependency change, and does not amend either decision:

1. Defer named A5/A6 formats; retain only explicitly defined dimensions. No A5/A6 identifier, mapping, or orientation is approved.
2. Exclude custom dimensions until their bounds, precision, and token rules are specified.
3. Defer stock profile selection.
4. Retain the provisional Book binding types, but defer named binding profiles.
5. Require all four sheet margins for fit calculations; omitted edges do not receive an inferred value.
6. Defer PDF/SVG export and rounded display measurements until coordinate precision, rounding, units, and display semantics are defined.

These dispositions authorize no inferred formats, profiles, compatibility entries, numeric bounds, omitted-margin defaults, or output rounding. With both named formats and custom dimensions deferred, there is no approved user-selectable trim source at this decision point; WP09 may continue only on explicitly supplied internal analytical dimensions and may not claim a complete user-facing configuration. The owner must approve a usable V1 trim source before that acceptance condition can pass. PDF/SVG serialization and rounded measurement display remain out of scope until their contracts are supplied. All work remains local/disposable nonproduction under OD-17/OD-18. No Book API/persistence, public project API, Paper runtime, production provisioning, deployment, or release is authorized.

## OD-20 — Explicit Book trim dimensions — 2026-12-13

**Owner decision: APPROVED.** Book trim width and trim height are explicit required configuration inputs, represented as exact decimal millimetre values. They are direct dimensions: do not use named A5/A6 format identifiers, infer dimensions, or look up selectable stock presets. Apply Book dimension validation and numeric rules only where those rules have already been explicitly established. This decision does not authorize arbitrary ranges, precision, token lengths, rounding, or reuse of Paper-specific OD-PAPER-07 limits for Book.

OD-20 supersedes only OD-19's then-current statement that Book had no approved user-selectable trim source. OD-19's remaining five dispositions and all other scope restrictions remain unchanged; OD-18 is unchanged. Generic API numeric rules require release-specific magnitude, scale, and token-length limits, but no Book trim bounds/precision/token ceiling are presently established. The private Book configuration also carries sheet width/height; OD-20 does not settle whether those are direct required values or selected from immutable resources, or define their numeric limits. Until the trim rules and sheet-dimension source/limits are approved, the private implementation may continue analytical calculations on explicit test dimensions, but cannot claim complete V1 input validation or WP09 acceptance. No public API, persistence, Book runtime, Paper runtime, deployment, or release is authorized.

## OD-21 — Book direct dimension token validation — 2026-12-13

**Owner decision: APPROVED.** Book trim width, trim height, sheet width, and sheet height are all explicit required inputs in millimetres. Do not map named formats, infer dimensions, or look up stock profiles/resources. Each dimension is inclusive **1–1,200 mm**. Accept at most **two fractional decimal places** without rounding or truncation. The raw token must contain only positive ASCII decimal syntax: digits with an optional decimal point and one or two fractional digits; no sign, exponent, whitespace, or thousands separators. Limit the token to **seven characters**. Reject missing, malformed, zero, negative, out-of-range, overprecision, and overlength values with field-addressed validation errors. Preserve exact decimal values through configuration and derivation. Dimension parsing/validation is independent of sheet-fit and four-edge margin validation.

OD-21 supplies the bounds, precision, and token rules that were the condition in OD-19 item 2 for direct dimensions; this does not authorize named-format mapping, presets, stock profiles, or inferred dimensions. OD-18, OD-19, and OD-20 otherwise remain unchanged. OD-21 does not approve exports, rounded display, Book persistence/API/runtime, Paper runtime, production provisioning, deployment, or release.

## OD-27 — Book Studio local saved workflow — 2026-12-18

**Owner approved in the Book Studio implementation conversation.** Extend the local/disposable Book scope to support explicit A5 (148 × 210 mm) and A6 (105 × 148 mm) trim selections and direct custom dimensions. Sheet dimensions and all four margins remain explicit. Permit configurable stock thickness with a disclosed 0.10 mm default. The existing 80 g/m² estimate remains provisional.

Authorize owner-scoped Book saved revisions and current-head PDF and SVG ZIP exports in local/disposable environments. Exports use per-sheet vector layouts with labeled page and blank slots, binding marks, exact decimal millimetres without rounding, and reject non-fitting layouts. The digital front/back guide instructs users to verify printer duplex orientation on a test sheet. The cover is a separate trimmed sheet with no extra wrap allowance. Physical print and binding performance remain unverified. Evaluate Book-specific export resource bounds locally before enabling downloads. Preserve shared authorization, revision concurrency and safe export identity rules. Production deployment and release remain outside this approval.

The owner subsequently approved stock thickness from 0.01 to 2.00 mm inclusive, with at most two fractional digits and a default of 0.10 mm. Reject unsupported values without rounding.

This decision supersedes the applicable OD-19–22 restrictions for the stated Book workflow only. It does not authorize hardcover, perfect binding, arbitrary binding profiles, Paper activation or changes to Brick behavior.

## Approval record

OD-01 through OD-06 and OD-08 through OD-26 are owner-approved. OD-07 authorizes only feasibility evaluation of stated candidates; OD-12 accepts provisional digital tuples, not production limits. OR-09 is approved only for the staged local/disposable nonproduction scope in OD-17, as modified solely for the WP09/WP10 dependency order by OD-18. OD-19 through OD-22 clarify WP09 Book scope and inputs without modifying OD-18. OD-23 and OD-24 specify only the digital stage presentation and synthetic CSV description fallback for WP10; OD-25 authorizes isolated Brick save/reopen; OD-26 authorizes only local/disposable Brick current-saved-revision export. OD-07 export-limit recommendations remain unapproved until separately accepted. OR-08 remains OPEN; production deployment/release and all separately gated capabilities remain unauthorized.

## OD-22 — Authenticated non-persistent Book calculation workflow — 2026-12-13

**Status: APPROVED.** Under OR-09, OD-17 and OD-18, authorize a local/disposable nonproduction Book calculation boundary and integrated client workflow that:

- accepts the OD-19 through OD-21 approved Book configuration, including required direct decimal-mm trim and sheet dimensions, four explicit margins, the two approved provisional bindings, and supported page-count/signature-capacity inputs;
- requires an authenticated existing MAKERVERSE session and the existing same-origin/CSRF protections;
- invokes only the existing private Book domain and presents deterministic imposition, printed pages, explicit blank slots, physical sheets/leaves, per-signature totals, marks, provisional material estimates, assembly instructions, and sheet-fit findings;
- remains calculation-only and non-persistent. It must not create projects/revisions/configuration records, call Paper code/runtime, use templates, or expose project/platform APIs.

The boundary must be disabled by default and explicitly enabled only by the sanctioned disposable test/local configuration. This decision does not authorize production exposure, deployment, release, project persistence, exports deferred by OD-19, or any change to OR-05, OR-08, OD-PAPER-05, the production database-clock fence, or OD-18. WP09 acceptance remains conditional on implementation and browser/test evidence. WP10 may start only after WP09 is actually accepted under its existing OD-18 ordering.

## OD-23 — Derived digital Brick instruction stages — 2026-12-13

**Status: APPROVED.** For WP10 Brick under OD-18, derive digital presentation stages by ascending placement Z-coordinate. Placements at the same Z-coordinate belong to the same stage; number distinct stages consecutively from 1 and order placements within each stage deterministically by placement ID. Public `Placement` input does not contain a stage field. These stages are a deterministic digital presentation sequence only; they do not represent physically validated assembly order, structural feasibility, or physical construction instructions.

This decision does not change the synthetic catalogue, placement geometry, connection/collision rules, persistence/API contracts, or any other owner decision. It authorizes no real-part compatibility, strength, safety, or buildability claim.

## OD-24 — Synthetic Brick catalogue CSV descriptions — 2026-12-13

**Status: APPROVED.** For the WP10 Brick CSV, use approved catalogue description metadata where available. Where the approved synthetic catalogue has no description, emit the deterministic neutral fallback `Synthetic catalogue part <partId>`. Escape CSV values correctly and deterministically. Do not add or imply real-world product descriptions, compatibility, manufacturer, supply, or physical-performance claims.

This decision supplies only the missing description value and CSV escaping rule for the approved synthetic scope. It does not amend OD-11/OD-18, select a commercial catalogue, authorize Paper runtime, project persistence, production deployment, or release.

## OD-25 — Private Brick saved configurations and revision reopen — 2026-12-13

**Status: APPROVED.** Under OR-09, OD-17 and OD-18, authorize a narrowly scoped local/disposable nonproduction WP10 extension for explicit Brick configuration save, owner-scoped immutable revision retrieval, and reopen. Brick persistence must use a Brick-specific schema/service and remain isolated from Paper persistence and Paper runtime. Saving is an explicit user action; the existing transient calculation behavior remains available and unchanged.

Every persisted revision records the exact immutable Brick catalogue release ID and version used for its derivation. Reopen resolves that exact retained release; it must never substitute the current release. If the requested release is absent or its integrity check fails, the operation fails closed with a clear safe error. Use the existing authenticated owner identity, CSRF/Origin enforcement, transactional revision/head invariants and revision-retention rules where applicable. Revisions remain immutable and owner-scoped.

This decision authorizes no templates, catalogue editing, cross-studio persistence, public/shared project APIs, Paper integration/runtime, physical compatibility or buildability claims, production infrastructure, deployment, or release. OR-05 and OR-08 remain OPEN; OD-PAPER-05 remains NOT SATISFIED and the production database clock remains FENCED. OD-18 and OD-22 through OD-24 are unchanged.

## OD-26 — Private Brick current saved-revision export — 2026-12-15

**Owner decision: APPROVED.** Under OR-09, authorize implementation and verification only in local/disposable nonproduction environments of `POST /api/v1/projects/{projectId}/exports` for PDF and CSV exports of the authenticated owner's current saved Brick revision. The request must identify the exact revision ID; reject stale or mismatched revisions and never substitute the current head. Before generation, verify owner scope, canonical saved snapshot, fingerprint, and the exact pinned catalogue release ID, version, and digest. Include project and revision identity in both output formats. Generate and validate the complete deterministic artifact before returning success; failures must not produce a partial download. Apply bounded artifact generation, concurrency controls, safe error handling, and cleanup. No Brick write or Paper operation receipt is created by export.

This decision does not authorize historical revision export, shared revision/recovery behavior, project deletion, Paper or Book export, Paper runtime, production activation/deployment/release, or changes to existing production security controls. Routes and UI remain disabled by default and confined to explicit disposable opt-in. OR-05 and OR-08 remain OPEN; OD-PAPER-05 remains NOT SATISFIED; the production database clock remains FENCED. WP11 remains IN PROGRESS and NOT ACCEPTED. Evaluation of OD-07 resource-limit candidates is authorized only for recommendation; candidate values are not approved by OD-26.

<a id="phase-7-pending-owner-decision-package"></a>

## Pending owner decision package — Phase 7 remaining work — 2026-12-15

**Status: PROPOSALS ONLY — NOT APPROVED.** The following A–D labels are package identifiers, not owner-decision IDs. They do not change OD-19, OD-PAPER-05, OD-26, OR-05, OR-08, WP11/WP12 status, the production database-clock fence, or any authorization. Do not implement a proposal until the owner explicitly approves its exact scope. The latest recorded evidence remains backend 253/253, Playwright 14/14, PostgreSQL 17.12, Flyway V1–V18 validation, V1→V18 upgrade/rollback assertions, repeat validation, cleanup 8/8, and OD-26 focused Brick export results of 13/13 PostgreSQL, 5/5 service, and 1/1 feature-gate tests. These are recorded local/disposable results; the suites were not rerun for this package.

The existing Graphify snapshot was generated 2026-12-11. Its query helps locate the older shared-project, Paper, Book and Brick relationships, but it predates Brick saved-revision export. Current relationships below were checked against source and tests, including `BookCalculationController` and `BookDesignDeriver`, the absence of a Book exporter/controller, the Paper persistence and pure exporter packages with no Paper runtime controller, and `BrickSavedRevisionExportController` → `BrickRevisionExportService` → `BrickProjectPersistence.readCurrentForExport`. The graph is not treated as current implementation or authorization evidence.

### Decision A — OD-19 Book export and display contract

**Decision required.** Define whether Book exports/display remain deferred, or approve a tightly bounded Book export and numeric-display contract. OD-19 item 6 currently defers PDF/SVG export and rounded display until coordinates, rounding, units and display semantics are specified. OD-20/OD-21 settle direct trim/sheet dimensions and their input tokens; they do not settle export behavior.

**Current implementation and evidence.** OD-10 supplies provisional digital Book rules; OD-19 defers format/profile/output choices; OD-20 and OD-21 establish the four explicit dimensions in mm, 1–1,200 mm inclusive, at most two fractional digits, a seven-character positive ASCII decimal token, and no inference. OD-22 authorizes only an authenticated, non-persistent calculation workflow. `BookConfiguration` retains exact `BigDecimal` dimensions. `BookImpositionPlanner` produces deterministic signatures, physical sheets, FRONT/BACK sides and two slots per side; `null` page numbers are explicit blank slots. `BookSummary` reports printed/blank pages, sheets, leaves and per-signature counts. `BookDerivedDesign` also carries marks, provisional material estimates, instructions and findings; `BookSheetFit` reports fit/out-of-bounds results. The current UI presents totals, slot/mark lists and estimates, not a graphical imposition preview. `BookCalculationController` returns a transient calculation and has no export or persistence path. No Book PDF/SVG exporter or export download test exists. Latest focused Book evidence recorded in the backlog is `BookCalculationPostgresHttpIntegrationTest` 3/3, `BookCalculationFeatureFlagTest` 1/1 and Playwright coverage of both bindings, fit/error states and approved calculation tuples; it is not export evidence.

| Contract area | Known / unresolved | Viable choices and consequences |
|---|---|---|
| Source and identity | There is no saved Book revision or Book persistence authorization. The only available source is the exact current calculation request/result. The general export architecture/API specifies a current immutable saved revision. Project/revision identity cannot truthfully be attached to transient calculations. | **A (recommended default):** retain deferral until source semantics are decided. **B:** explicitly authorize a Book-only exception exporting the exact current transient calculation; this amends the saved-revision source rule for Book and cannot claim project/revision identity. **C:** separately authorize Book save/revision/resource pinning, then export only its current saved head; largest and most consistent with the general export architecture. |
| Formats and contents | OD-19 defers PDF/SVG. OD-03/ADR-016 already specify ZIP packaging for multi-sheet Paper/Book SVG, but do not settle the Book page artwork/content or authorize an exporter. | **A:** keep both deferred. **B (recommended bounded scope):** approve PDF only for the transient result; show each signature/sheet/front/back, page numbers, explicit blank slots, binding marks and digital instructions/summary. **C:** approve PDF plus the already-specified per-sheet SVG ZIP; adds SVG geometry, manifest and cross-format consistency tests. No option may imply physical validation. |
| Page/leaf/sheet/signature representation | Existing domain counts and slot hierarchy are deterministic. Print-side order is represented in code; final user-facing page labels, duplex flip/turn instructions, binding/cover sheet placement and the visual blank-slot treatment are not a complete accepted artifact contract. | **A:** retain current accessible lists only. **B (recommended for PDF):** preserve signature → sheet → side → slot order and show a visibly labeled blank for every null slot; do not add or remove pages. Owner must define any duplex/turn or cover-sheet semantics rather than infer them from the code. |
| Preview and decimal display | Current page shows lists and numeric summaries, not a diagram preview. Derived `BigDecimal` values are emitted as JSON numbers and rendered by JavaScript; there is no declared UI rounding rule or measurement display contract. | **A:** keep current display and defer further precision claims. **B (recommended):** transmit/display derived measurements as canonical decimal strings with `mm`, no rounding/truncation; integer counts remain integers. **C:** specify fixed display scale and rounding mode; this is more compact but may hide derived precision and requires named rules for every measurement. |
| Fit and failures | Calculation returns `FITS`/`DOES_NOT_FIT` and may still return a design. No Book export error mapping or partial-download behavior is implemented. | **A:** allow export with a prominent non-fit notice. **B (recommended for print-oriented PDF):** refuse export when fit is not `FITS`, while retaining the calculation result and fit diagnostics. Define the safe error/status and ensure no partial artifact. If non-fit export is allowed, the artifact must visibly preserve that warning. |
| Resources | OD-07 allows evaluation of candidate export bounds, not their adoption. Brick's 2,000 placements/10 MiB/30 s/two slots are not Book evidence. Book has approved input bounds (8–64 printed pages and approved capacities in the existing calculation scope; dimensions per OD-21), but no measured export size/time/memory limits. | **A:** defer export until bounded evaluation. **B (recommended):** authorize a local/disposable Book-specific OD-07 candidate evaluation before implementation limits are chosen. Do not copy Brick candidates as Book limits. |

**Recommendation.** Keep Book export deferred by default until the owner chooses the source model. This preserves OD-19 and the existing API/architecture rule that exports come from an immutable current saved revision. If minimizing work is more important than that common source rule, the owner may explicitly approve the transient exception in the alternative wording below; doing so requires reconciling the general export API/architecture. Otherwise, a later saved-revision option needs a separate Book persistence, schema and resource-pin decision. In either case, no output or numeric rule should be implemented until page/cover/duplex semantics, fit failure, display formatting, safe errors and Book-specific OD-07 candidates are decided.

**Exact proposed approval wording (recommended conservative option; proposal only):**

> I confirm OD-19's Book PDF/SVG export and rounded-display deferral remains in force. No Book export endpoint, download UI, display-rounding change, or export implementation is authorized by OD-22. Before reconsidering export, prepare a separate owner decision that explicitly selects either (a) a non-persistent current-calculation source and its exception to the immutable-saved-revision export rule, or (b) a separately authorized Book saved-revision lifecycle followed by current-head export. All format, page/cover/duplex, fit-failure, display, identity and resource-limit semantics must be approved before implementation. Existing Book calculation behavior remains unchanged.

**Alternative B wording (only if the owner expressly chooses to amend the source model):**

> I authorize a local/disposable, authenticated, non-persistent Book PDF export from the exact current Book calculation request/result, and I explicitly approve this Book-only exception to the general immutable-saved-revision export source rule. SVG remains deferred. The artifact and display must follow the separately agreed page/slot, blank-page, cover/duplex, unit/rounding, fit-failure, identity and resource bounds contract. No project/revision identity may be claimed. This does not authorize Book persistence, shared export infrastructure, production exposure or release.

If the owner retains the deferral, WP09 calculation remains usable and no export/display implementation follows. If the owner chooses saved revisions, a separate Book persistence/revision and resource-pin decision is required first.

### Decision B — OD-PAPER-05 Paper runtime readiness

**Decision required.** Decide whether to authorize a disposable-only Paper route/security integration slice to complete the remaining route-specific evidence, while keeping ordinary runtime and production disabled. This is distinct from satisfying OD-PAPER-05 and distinct from any later runtime activation decision.

**Controlling requirement and source-grounded status.** OD-PAPER-05 keeps runtime activation gated until Paper subtype migration/constraints, canonical bytes/fingerprint, protected-vector tests, atomic persistence, ownership/rollback, recovery/reconciliation, resource compatibility, required security checks, and PostgreSQL integration tests pass. The latest `PROJECT_STATUS.md` matrix records the following local evidence:

| OD-PAPER-05 condition | Current evidence | Disposition / gap |
|---|---|---|
| Subtype migration and relational constraints | V6 onward; `CoreSchemaPostgresIntegrationTest`; `PostgresMigrationUpgradeIntegrationTest`; full V1–V18 run. | Satisfied for the implemented private persistence schema. |
| Canonical bytes and fingerprint | `PaperCanonicalizerTest`, `PaperRawInputFingerprintTest`, immutable fingerprint implementation. | Satisfied locally. |
| Protected input/fingerprint vectors | Behavioral raw-input tests consume both protected vector fixtures; fixture hashes remain protected. | Satisfied locally. |
| Atomic persistence | `PaperProjectPersistencePostgresIntegrationTest` 22/22 in latest full run; project/revision/subtype/snapshot/fingerprint/head/receipt/recovery writes are transaction-tested. | Satisfied for internal persistence operations. |
| Ownership and rollback | Owner-isolation, conflicting writes and injected rollback assertions in `PaperProjectPersistencePostgresIntegrationTest`. | Satisfied for internal persistence operations. |
| Recovery and reconciliation | Interrupted admission, lost acknowledgement, reconciliation and exact replay cases in the same PostgreSQL class. | Satisfied for implemented internal mutation protocol. |
| Approved-resource compatibility | `PaperSaveContractTest` and persistence/readback checks cover approved profile/version combinations. | Satisfied locally for approved V1 resources. |
| PostgreSQL integration | Full local/disposable suite passed 253/253, PostgreSQL 17.12 V1–V18 and V1→V18 upgrade/rollback/repeat validation. | Satisfied for internal persistence; this does not imply route-level runtime integration. |
| Runtime/API security checks | Generic `SecurityBoundaryTest`, `CsrfHttpFlowTest`, security-role and rate-limit tests pass. No Paper runtime controller/API route or Paper frontend is registered. | **Partially evidenced.** The Paper-specific authentication/session/CSRF/Origin/owner/error/rate-limit path cannot be verified while no Paper route exists. |

Pure calculations, `PaperPdfExport` and `PaperSvgZipExport` exist, but exporters are not wired to a Paper controller or public API. `PaperProjectPersistence` remains an internal persistence service, not a Paper runtime route. The only concrete gap in the recorded OD-PAPER-05 matrix is route/runtime-specific security integration evidence. This package does not reopen the approved numerical guarantee, layout contract, profile contract or OD-PAPER-08.

**Alternatives and consequences.**

- **A — Keep the current gate unchanged (safe default):** no new code or route. OD-PAPER-05 remains NOT SATISFIED; Paper runtime and its UI stay absent. This has no security or scope cost but leaves WP11 Paper-facing behavior blocked.
- **B — Authorize a disposable-only integration slice (recommended):** permit the minimum Paper-specific API/controller wiring needed to exercise the already-approved CREATE/SAVE contract and route security in the sanctioned isolated PostgreSQL environment. Require both disposable Spring profile and explicit default-false opt-in; test authentication/session expiry, CSRF/Origin, ownership masking, validation/error mapping, rate limiting, database privileges, atomic persistence, rollback and replay. No ordinary-runtime route, Paper UI, production activation, COPY, templates or export endpoint. This closes evidence gaps without treating the feature as generally active.
- **C — Authorize full runtime/API integration now:** larger scope, more route and UI states, and more security surface before the gate's missing runtime security evidence is known. This would risk conflating a route test with approval to activate Paper; it is not recommended.

**Recommended sequence.** First authorize option B. Implement and test only that disposable integration path against the exact already-approved API contract. Publish a requirement/evidence matrix, run focused and sanctioned regression, and reassess OD-PAPER-05. Do not enable ordinary runtime. If every condition is then met, obtain a separate explicit owner decision for any non-disposable runtime activation; production exposure additionally remains subject to OR-05/OR-08, production database-clock provisioning and deployment/release gates. No external production evidence is necessary merely to run the local/disposable gate tests, but it remains mandatory for the applicable production gates.

**Exact proposed approval wording (proposal only):**

> I authorize a Paper-specific API/security integration slice for local/disposable nonproduction verification of the existing approved Paper V1 CREATE/SAVE contract, solely to close the route-level security and PostgreSQL evidence gap recorded for OD-PAPER-05. Register any route only with the sanctioned disposable profile and an explicit server-side flag that defaults false. Add the minimum controller/application wiring and focused PostgreSQL/browser-security tests needed for authentication/session, CSRF/Origin, owner isolation, validation and safe errors, rate limiting, database privileges, rollback and exact replay. This authorization does not satisfy OD-PAPER-05, enable ordinary runtime, authorize a Paper UI, COPY, templates, Paper export endpoints, production deployment, production clock provisioning/unfencing, or release. After evidence is recorded, return for a separate activation decision.

If this is not approved, no Paper route or substitute integration harness may be added under this proposal. OD-PAPER-05 remains NOT SATISFIED. No decision is requested here to change any already-approved Paper contract.

### Decision C — Additional shared export infrastructure

**Decision required.** Whether to authorize any studio-neutral export abstraction beyond OD-26. No such abstraction is a prerequisite for the already completed Brick slice.

| Option | Benefits | Costs / risks | Current fit |
|---|---|---|---|
| Keep studio-specific exporters (recommended now) | Preserves each format's domain rules; Brick's verified controller/service remain bounded; Paper generators remain pure; no speculative API or dependency. | Repeated transport/bounds patterns may emerge if a second export implementation is authorized. | Best current fit: Book export is deferred, Paper runtime is gated, and OD-26 has one approved consumer. |
| Extract narrow artifact-delivery utilities later | Could share safe response headers, complete-buffer response construction and a tested admission/timeout primitive without merging studio serializers. | Requires at least one more accepted consumer and careful policy parameterization; can add abstraction overhead now. | Reassess after a second studio contract and evidence exist. |
| Build a broad export registry/framework | Common format negotiation, capability registry, spooling, manifests and routing. | Highest coupling and test surface; premature while schemas, saved-source semantics, resource bounds and studio eligibility differ. | Not justified or authorized now; WP05's typed studio API registry is also not implemented by OD-26. |

**Recommendation and proposed disposition.** Keep studio-specific domain exporters; do not extract common infrastructure now. Revisit a narrow transport/helper abstraction only after a second studio's export contract and implementation are approved, and measure whether the repeated code is genuinely shared. Keep format serializers, geometry/layout, saved-source selection and validation studio-specific. No broad registry, common persistence, Paper/Book route or alteration to the Brick export is proposed.

**Exact proposed wording:**

> I confirm OD-26 remains the only current saved-revision export implementation authorization. I do not authorize additional cross-studio export infrastructure at this time. Reconsider only after another studio export contract is approved and an implementation demonstrates concrete shared behavior; any future shared scope requires a separate bounded decision. Existing Brick, Paper and Book behavior and all current gates remain unchanged.

Choosing this disposition leaves WP12 package-wide completion outstanding but avoids an owner decision being inferred from architectural convenience. Broader shared infrastructure would still require accepted per-studio source, content, errors, resource and test contracts, plus WP05 dependency resolution.

### Decision D — WP13/WP14 prerequisites and authorization boundary

**Decision required.** Whether to authorize local/disposable WP13 security/operations preparation and WP14 evidence-harness work before deployment-managed prerequisites exist. Backlog presence is not itself authorization. OD-17 explicitly covers staged WP0–WP6 local work; OD-18/OD-22/OD-25/OD-26 authorize the stated later studio slices. No specific current decision authorizes WP13/WP14 implementation or production operations.

| Requirement | Current evidence | Remaining dependency / classification |
|---|---|---|
| Safe error handling, authentication/session, CSRF/Origin, rate limiting and least privilege | Local unit, PostgreSQL and Playwright evidence exists across auth, project listing, Brick workflows and export; latest aggregate is 253/253 and 14/14. | Partial application coverage, not a complete WP13 ASVS/control matrix. Additional local WP13 work requires explicit scope authorization; independent review is not claimed. |
| Health/readiness behavior | `/api/v1/health`, `/live`, `/ready` and local tests exist. | No target deployment probes, orchestration behavior or operational SLO has been verified. Requires target environment/configuration evidence. |
| Key/configuration validation and retention | Fail-closed local key-ring validation, exact retention cleanup and role permissions have PostgreSQL evidence. | Production key custody/deployment configuration remains external; OR-08 stays OPEN. Owner cannot substitute test keys for production custody. |
| Proxy boundary | `ClientAddressResolver` implements direct mode by default and allowlisted proxy mode with a canonical header; host tests pass. | OR08-05 needs actual deployed proxy peer CIDRs, header stripping/overwrite, direct-access restriction and request-path evidence. External deployment evidence. |
| Database clock and migration behavior | Disposable PostgreSQL V18 migration/upgrade/repeat validation and fenced-lineage tests pass. | Production database-clock authority remains FENCED; production provisioning/evidence is external and unauthorized here. |
| Backup/restore, alerting, incident procedures and operations | Existing retention/cleanup functionality is locally tested. The latest WP13 backlog still requires backup/restore, alerts and runbooks in the target isolated environment. | Operational design, target storage/monitoring and restore exercises are not evidenced. Requires owner-selected deployment/operations contract and external environment. |
| Target workload/resource limits | Brick's local candidate checks are limited to the 2,000-placement/10 MiB/30 s/two-slot observations; peak RSS and target-equivalent workload are unmeasured. | OD-07 values are evaluation candidates only. Target-equivalent hardware/container evidence and owner disposition required; do not adopt limits. |
| Full V1 acceptance crosswalk, accessibility/visual review and release manifest | Current suite and design-reference approval exist; all local snapshots above are verified. WP11 still lacks complete all-studio/state acceptance and implemented-state owner visual review; WP12 is partial. | Remaining package acceptance, row-level immutable evidence, owner visual disposition and separate release decision. No release authorization exists. |
| Independent security review | OR-08 local implementation evidence exists. | OR-08 is OPEN; no independent certification or penetration test is claimed. Any independent-review procedure still requires its governing decision and evidence conditions. |

**Alternatives.** (1) Defer WP13/WP14 implementation until prerequisites and a specific authorization are provided; only existing authorized package work continues. (2) Authorize a bounded local/disposable WP13 preparation package (control matrix, tests, local runbooks, fail-closed configuration and backup/restore harness), expressly excluding production controls and external OR-08 evidence. (3) Authorize a bounded local WP14 evidence-manifest/crosswalk and test-harness task, with no deployment/release or claims that target gates passed. Options 2 and 3 can be approved independently; WP14's final acceptance still depends on WP13/security, all applicable package gates, target workload evidence and owner dispositions.

**Recommendation.** Defer final WP13/WP14 acceptance and production operations. If the owner wants active local progress, authorize option 2 and/or 3 with exact local-only bounds; do not treat that as satisfying OR-08 or as release preparation permission. External proxy, production key custody, production clock and target workload remain separate prerequisites.

**Exact proposed authorization wording (optional local preparation only):**

> I authorize a bounded WP13 and WP14 preparation increment in local/disposable nonproduction environments only: build an applicable security-control/evidence crosswalk, add tests for locally implementable controls, and prepare/test backup/restore and operational verification harnesses only against disposable data. Do not change production security settings, provision production infrastructure, unfence a database clock, claim target workload capacity, perform an independent security assessment, close OR-05/OR-08, activate Paper, or deploy/release. Keep WP13/WP14 incomplete until their target-environment, security, owner-disposition and release prerequisites are independently evidenced. Any production operation or release requires separate authorization.

### Cross-decision dependencies

```mermaid
flowchart TD
  A[Owner settles Book output/display contract] --> A2[If approved: transient Book export work and Book-specific OD-07 evaluation]
  A2 --> C{Second approved export consumer exists?}
  C -->|Evidence shows concrete common behavior| C2[Propose a narrow shared delivery utility]
  C -->|No| C3[Keep studio-specific exporters]
  B[Owner authorizes disposable-only Paper integration tests] --> B2[Implement/test route security and PostgreSQL evidence]
  B2 --> B3[Reassess OD-PAPER-05 with evidence]
  B3 --> B4[Separate activation decision; production gates remain separate]
  D[Owner authorizes bounded local WP13/WP14 preparation, if desired] --> D2[Local matrices, tests and disposable operational harness]
  D2 --> D3[Target environment + OR-08 disposition + workload evidence]
  D3 --> D4[Owner acceptance and separate production/release authorization]
```

Decision A is independent of B and D only if it remains transient; choosing saved Book revisions adds a new persistence authorization and dependency. Decision C is not a prerequisite to A or OD-26. A local Paper integration authorization would not satisfy OD-PAPER-05 until all test results are recorded, and satisfying that gate would not by itself authorize ordinary/production activation. WP13/WP14 local preparation can be separately authorized, but their final acceptance depends on external evidence and owner dispositions.

**Current prohibited/gated work remains unchanged:** no Book export until OD-19 is explicitly amended; no Paper runtime/routes/UI/export until OD-PAPER-05 is satisfied and separately authorized; no shared export infrastructure beyond OD-26; no generic shared revision/recovery or project deletion; no OR-05 or OR-08 closure by inference; no production clock unfencing, deployment or release. WP11 and WP12 remain IN PROGRESS, NOT ACCEPTED.

