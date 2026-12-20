# MAKERVERSE 28-Day Implementation Plan

## Acceptance automation

The local campaign implements repeatable evidence evaluation, disposable operational probes, visual archiving, resource summaries and release preflight. Run the [single acceptance command](V1_ACCEPTANCE_AUTOMATION.md) after relevant changes. Target exercises, owner decisions and gated studio implementation retain their existing authorization boundaries.


## AI-only completion campaign

The [completion assessment](AI_ONLY_COMPLETION_REPORT.md) records the local implementation and verification. Remaining owner decisions and target evidence are tracked in the [blocker register](closure/BLOCKER_REGISTER.md).


The resumed local verification passed. Further target work requires the authorization and evidence specified in the blocker register.

## Final blocker resolution — 2026-12-19

Local evidence preparation and verification are recorded in the [blocker register](closure/BLOCKER_REGISTER.md). Remaining owner decisions, target evidence and separate authorization gates retain their existing scope. Paper runtime and release remain gated.

## Local cross-studio checkpoint — 2026-12-19

The [audit](CROSS_STUDIO_AUDIT_20261219.md) confirms the authorized Book and Brick local workflows and private Paper domain checks. The remaining gates and release authorization are unchanged.

## Paper domain gaps — 2026-12-18

Private PDF/SVG panel labels and single-sheet material estimates are implemented. The sanctioned regression passed 283 backend and 18 Playwright tests. The focused suite passed 37 tests. OD-PAPER-05 remains NOT SATISFIED. See the [completion report](PAPER_COMPLETION_REPORT.md) and [evidence manifest](evidence/paper-domain-gaps-20261218/manifest.json).

## Final Paper evidence verification — 2026-12-18

The earlier 279-test run excluded the final demo test. The complete rerun passed 280/280 backend, 18/18 Playwright, 22/22 Paper persistence and 10/10 Paper HTTP tests. The focused suite passed 58/58, frontend units passed 13/13 and the build passed. The final demo test is included in the rerun. OD-PAPER-05 remains NOT SATISFIED. See the [report](PAPER_COMPLETION_REPORT.md) and [hash manifest](evidence/paper-final-20261218/manifest.json).

## Paper campaign — 2026-12-18

Paper campaign, 2026-12-18. Private save-layout derivation now uses the shared net generator. Runtime activation remains subject to OD-PAPER-05 and separate authorization. See [completion report](PAPER_COMPLETION_REPORT.md).


## Independent evidence integrity verification — 2026-12-18

The final sanctioned `.\frontend\scripts\test-e2e.ps1` exited 0 with **277/277 backend** and **18/18 Playwright** tests passed. Backend failures, errors and skips were zero. PostgreSQL 17.12 validated V1–V18, upgrade and rollback assertions passed, repeat migration found V18 current, and **9/9** disposable resources were removed. The preceding browser run failed on a mobile Brick digest overflow; the corrected layout passed the final run.

WP14 has 5 scoped PASS, 5 BLOCKED, 3 NOT AUTHORIZED and 1 NOT SATISFIED. Linux CSV/PDF measurements and script failure-path tests passed in an isolated local container. Native snapshots were unavailable and target capacity remains unverified. See the [integrity audit](EVIDENCE_INTEGRITY_AUDIT_20261218.md) for provenance, scan limits and remaining gates. WP11/WP12 remain IN PROGRESS and NOT ACCEPTED. OR-05 and OR-08 remain OPEN, OD-PAPER-05 NOT SATISFIED, and the production clock FENCED.

## Historical gates-exhaustion verification — 2026-12-18 (276/276)

The final sanctioned `.\frontend\scripts\test-e2e.ps1` exited 0. Backend **276/276** passed with 0 failures, errors or skips; Playwright **18/18** passed. PostgreSQL 17.12 validated V1–V18, the upgrade and rollback assertion passed, repeat migration found V18 current, and **9/9** disposable resources were removed. Same- and cross-cluster restores and 14/11 failure-path scenarios passed. Frontend unit tests passed 13/13 and the build passed separately.

The campaign corrected rename keyboard focus and Paper tab-overlap error classification, hardened offline security and WP14 blocker validation, and added separate-format Brick memory workloads. Focused Paper tests passed 26/26; CSV and PDF host checks passed 1/1 each. WP14 blocker scenarios passed 8/8 and offline security declaration scenarios 10/10. Windows did not provide Linux RSS or cgroup readings. The full suite's process-wide PDF sample cannot establish target container capacity.

See [visual evidence](WP11_VISUAL_EVIDENCE.md), [OD-07 measurements](OD_07_LOCAL_RESOURCE_EVIDENCE.md), [Paper evidence](PAPER_LOCAL_ACCEPTANCE.md), and the [WP14 campaign manifest](evidence/wp14-20261218-campaign/manifest.json) and [blocker register](evidence/wp14-20261218-campaign/blocker-register.json).

WP11 and WP12 remain IN PROGRESS and NOT ACCEPTED. The WP14 manifest has nine non-PASS rows, comprising 5 BLOCKED, 3 NOT AUTHORIZED and 1 NOT SATISFIED. OR-05 and OR-08 remain OPEN, OD-PAPER-05 NOT SATISFIED, and the production clock FENCED. No activation, deployment, release, physical validation or independent security assurance is established. The 274/274 checkpoint below is historical.

## Historical local work campaign — 2026-12-18 (274/274)

The final sanctioned .\frontend\scripts\test-e2e.ps1 run passed **274/274 backend tests** (0 failures, errors or skips) and **18/18 Playwright tests**. PostgreSQL 17.12 validated all **18** Flyway migrations, the V1-to-V18 upgrade and rollback assertion passed, and repeat validation found V18 current. Same- and cross-cluster disposable restores passed; all **9/9** disposable resources were removed. Frontend unit tests passed **13/13** and the build passed separately.

The campaign added bounded validation-path reflection, exact export-byte and placement-boundary tests, per-worker allocation and repeated/concurrent workload observations, three local screenshot comparisons, a 60-image responsive route matrix, request-size measurements, and an offline WP14 manifest validator. The validator's synthetic checks passed **9/9** after strict version and duplicate-field checks were added. The local manifest returned the expected blocked disposition with nine outstanding rows. See [visual evidence](WP11_VISUAL_EVIDENCE.md), [responsive matrix](evidence/wp11-20261218-matrix/manifest.json), [WP14 local manifest](evidence/wp14-20261218-local/manifest.json), [capture manifest](evidence/wp11-20261218-final/manifest.json), [OD-07 evidence](OD_07_LOCAL_RESOURCE_EVIDENCE.md), [Paper evidence](PAPER_LOCAL_ACCEPTANCE.md), and [WP14 procedure](WP14_ACCEPTANCE_PROCEDURE.md).

WP11 and WP12 remain IN PROGRESS and NOT ACCEPTED. The selected visual captures do not establish full implemented-state owner disposition. WP13 and WP14 retain target-evidence and release gates. OD-07 values remain candidates. OD-19 Book export/display remains deferred, OR-05 and OR-08 remain OPEN, OD-PAPER-05 remains NOT SATISFIED, and the production database clock remains FENCED. No production deployment, activation, release or independent security assurance is established. Earlier checkpoints below are historical.


## Local acceptance campaign — 2026-12-18

The final sanctioned `.\frontend\scripts\test-e2e.ps1` run passed backend **267/267** with zero failures, errors or skips and Playwright **15/15**. PostgreSQL 17.12 validated V1–V18, the upgrade and rollback assertions passed, repeat migration found V18 current, and all nine disposable resources were removed. Both same-cluster and distinct-cluster restore checks passed. The earlier 264/264 checkpoint and failed intermediate attempts below are historical.

The local campaign added bounded receipt-guard retry after confirmed rollback, isolated test teardown, repeat/concurrent workload observations, responsive header correction, stricter catalog/privilege comparison and offline evidence validators. See [the criterion-level evidence](PHASE_7_ACCEPTANCE_EVIDENCE.md), [visual evidence](WP11_VISUAL_EVIDENCE.md), and [cross-cluster procedure](CROSS_CLUSTER_RECOVERY_PROCEDURE.md). The catalog comparison normalizes unbounded text/varchar casts in CHECK and predicate deparsing; it cannot prove arbitrary SQL equivalence.

WP11 and WP12 remain IN PROGRESS and NOT ACCEPTED. WP13/WP14 target evidence and formal dispositions remain outstanding. OR-05 and OR-08 remain OPEN, OD-PAPER-05 NOT SATISFIED, and the production database clock FENCED. Local measurements do not approve OD-07 limits or establish production capacity, independent assurance, deployment or release.

**Historical local evidence — 2026-12-18 (264/264):** The full sanctioned run passed 264/264 backend and 15/15 Playwright tests, V1–V18 validation, upgrade/rollback and repeat migration, and 8/8 cleanup. The restore exercise now checks public table data, schema structure and effective runtime privileges in the disposable cluster; 12 isolated failure scenarios passed. See [the recovery runbook](LOCAL_RECOVERY_RUNBOOK.md) and [acceptance evidence](PHASE_7_ACCEPTANCE_EVIDENCE.md). Target evidence and formal acceptance remain gated.

**Local preparation checkpoint — 2026-12-18:** The full sanctioned regression passed 264/264 backend and 15/15 Playwright tests with V18 current, upgrade/rollback and repeat validation passed, and 8/8 resources removed. Local backup/restore verification and the security-control crosswalk are recorded in [LOCAL_SECURITY_CONTROL_CROSSWALK.md](LOCAL_SECURITY_CONTROL_CROSSWALK.md). Project creation retries preserve the original operation identity. WP13/WP14 final acceptance and production release remain gated.

## Paper HTTP verification — 2026-12-18

The full sanctioned .\frontend\scripts\test-e2e.ps1 run passed backend **264/264** (0 failures, errors or skips) and Playwright **15/15**. Paper HTTP PostgreSQL tests passed **10/10**, the feature-gate test **1/1**, and migration upgrade **1/1**. PostgreSQL 17.12 validated V1–V18; the V1→V2 rollback assertion and V1→V18 upgrade passed, and repeat validation found V18 current. Cleanup removed all six disposable containers, the volume and the network.

The authentication keyboard test now waits for the skip link to render before pressing Tab. Its focus assertions remain in place and passed in the full run. Earlier failures and the interrupted Docker attempt below are historical. This result supersedes the earlier 261/261 aggregate.

The Paper CREATE/SAVE adapter requires the disposable profile and explicit default-false flag. OD-PAPER-05 remains NOT SATISFIED, OR-05 and OR-08 remain OPEN, and the production clock remains FENCED. No general Paper activation or production authorization follows from this run.

**Paper HTTP verification follow-up:** The expanded focused PostgreSQL HTTP suite passed 10/10. The subsequent browser retry was interrupted and Docker became unavailable. The successful 261/261 full regression below predates the three additional tests; a full rerun remains outstanding.

**Status:** Approved V1 planning baseline. Shared foundation was authorized 2026-12-02; staged Phase 7 implementation WP0–WP6 is authorized locally under OD-17. OD-18 authorizes isolated private WP09 Book then WP10 Brick; OD-25 adds Brick-only save/reopen and OD-26 authorizes the local/disposable current saved-revision Brick export slice. The narrow disposable Paper CREATE/SAVE HTTP integration is separately authorized and verified but does not satisfy OD-PAPER-05. WP09 and WP10 are accepted for their approved local/disposable scopes. WP11's specifically authorized local/disposable slices—listing, metadata shell/detail, rename, Brick-only revision history with exact read-only selection, and the Paper HTTP adapter—are complete and verified. WP11 as a package remains **IN PROGRESS, NOT ACCEPTED** against the broader backlog criteria; see the acceptance matrix in [`PHASE_7_IMPLEMENTATION_BACKLOG.md`](PHASE_7_IMPLEMENTATION_BACKLOG.md#wp11-acceptance-matrix). Shared revision/recovery and project deletion require separate explicit authorization; general Paper runtime remains gated by OD-PAPER-05. Production deployment/release and separately gated capabilities remain unauthorized.

**Latest full sanctioned regression — disposable Paper HTTP slice — 2026-12-15:** Backend **261/261**, Playwright **15/15**; PostgreSQL 17.12 validated all 18 migrations, the expected V1→V2 rollback assertion and successful legacy-data-preserving V1→V18 upgrade passed, repeat validation found V18 up to date, and cleanup removed 8/8 resources. The newly approved disposable Paper CREATE/SAVE HTTP slice passed focused PostgreSQL HTTP coverage 7/7 and focused browser-enabled verification (backend 7/7, Playwright 15/15). The WP12 aggregate 253/253 and 14/14 recorded below is superseded as the latest total; its Brick export-specific evidence remains valid. Paper runtime remains inactive outside explicit disposable opt-in; OD-PAPER-05 is NOT SATISFIED, OR-05/OR-08 remain OPEN, production clock FENCED, and production deployment/release unauthorized.

**Historical pending owner decision package:** See [OWNER_DECISIONS.md §Phase 7 remaining-work package](OWNER_DECISIONS.md#phase-7-pending-owner-decision-package). Its Paper route-security proposal was subsequently approved only as a narrow local/disposable CREATE/SAVE integration slice; that authorization did not satisfy OD-PAPER-05 or authorize general Paper runtime. Book export/display, shared-export and WP13–WP14 remain governed by their existing decisions. WP11 and WP12 remain IN PROGRESS, NOT ACCEPTED.
**Execution hierarchy:** Phase 4 — Parallel full-stack implementation → Milestone 7 — Backend, database and authentication → Step 7.1 — Backend and database implementation. The separately named Phase 7 is distinct. OR-09 is approved under OD-17 for staged WP0–WP6 local/disposable nonproduction implementation; OD-18 authorizes only the stated WP09/WP10 Book/Brick scope and changes no other package dependency. Production deployment/release and separately gated capabilities remain excluded.
**Planning window:** 28 calendar days; use the 65–85 development-hour capacity in this request.
**Scope:** An internal feasibility and readiness milestone. It is not a public MVP or a reduced V1 release.

**Goal:** Use the available 28 days to test the main technical risks and prepare an evidence-based plan for the complete approved V1.

**Architecture:** One Spring Boot modular monolith with shared platform modules and independent Paper, Book, and Brick algorithms. PostgreSQL remains authoritative for saved projects. The backend owns calculations, validation, instructions, and exports; React renders the returned results.

**Tech stack:** React, TypeScript, Vite, Three.js/React Three Fiber where justified, Java 21, Spring Boot, Spring MVC, PostgreSQL, Flyway, Spring JDBC, Maven, npm, JUnit, frontend unit tests, Playwright, Docker, and Docker Compose. Conditional libraries and production infrastructure remain subject to approved ADRs and feasibility evidence.

**Source documents:** [PRD](PRD.md), [SPEC](SPEC.md), [Product Decisions](PRODUCT_DECISIONS.md), [Architecture](ARCHITECTURE.md), [Data Model](DATA_MODEL.md), [API Specification](API_SPECIFICATION.md), [Technology Stack](TECH_STACK.md), [Architecture Decisions](ARCHITECTURE_DECISIONS.md), [Security Design](SECURITY_DESIGN.md), [Owner Decisions](OWNER_DECISIONS.md), [Feasibility Plan](FEASIBILITY_PLAN.md), and [Differentiation Hypotheses](DIFFERENTIATION_HYPOTHESES.md).

## Global constraints

- Preserve the complete approved Paper, Book, and Brick V1 scope and acceptance criteria.
- Keep domain calculations deterministic, backend-authoritative, and independently testable.
- Persist immutable revisions with optimistic concurrency and conflict recovery; never silently overwrite or discard either version.
- Save well-formed construction-invalid drafts; block only the affected export when validation requires it.
- Keep user projects owner-scoped; use the approved application-managed sessions and password policy.
- Treat API numeric bounds as feasibility candidates only until tests establish suitable values.
- Keep synchronous exports conditional on the approved feasibility gate.
- Do not add Supabase, RLS, billing, Redis, microservices, arbitrary uploads, or unapproved infrastructure.
- Do not claim implementation, AI-analysis, physical-output, accessibility, security, or release results without evidence. Use the owner-approved AI-only acceptance model; no synthetic result is participant or independent human evidence.
- Shared foundation scaffolding was authorized by the owner's 2026-12-02 request. The Step 7.1 sequence remains in `TASK_BREAKDOWN.md`. Disposable feasibility prototypes T08–T10 are authorized as recorded in the owner decisions. The owner-approved AI-only acceptance model removes participant observation as a V1 prerequisite; physical experiments remain unauthorized. OD-17 authorizes staged Phase 7 WP0–WP6 implementation only in local/disposable nonproduction environments. Studio-specific gates remain binding: Paper runtime/public endpoints remain gated by OD-PAPER-05; COPY and template instantiation remain excluded. Cursor listing, metadata-only project shells and the narrow project-detail projection are implemented only under separate local/disposable authorizations and remain disabled in ordinary runtime. Production deployment/release each need separate approval.
- The original 28-calendar-day and 65–85-hour capacity estimate is preserved. It does not imply all three studios fit; the priority remains Paper, Book, then Brick.

## Current implementation baseline

**WP12 full verification checkpoint — 2026-12-15 (aggregate superseded by the later Paper HTTP full regression above):** The complete sanctioned `frontend/scripts/test-e2e.ps1` runner passed backend **253/253** (0 failures, 0 errors, 0 skipped) and Playwright **14/14**. App, migration, and backend-test images built. PostgreSQL 17.12 validated all **18** Flyway migrations; `PostgresMigrationUpgradeIntegrationTest` passed **1/1**, including the expected V1→V2 rollback assertion and successful legacy-data-preserving V1→V18 upgrade. Repeat validation reported schema V18 current and up to date. `BrickCalculationPostgresHttpIntegrationTest` passed **13/13** in the full suite; `BrickRevisionExportServiceTest` **5/5** and `BrickSavedRevisionExportFeatureFlagTest` **1/1** also passed. The runner removed all **8/8** disposable resources (six containers, one volume, one network). The focused sanctioned export run passed the PostgreSQL class **13/13** and all browser tests **14/14**; the Playwright journey inspected CSV/PDF downloads and saved identity. WP11 remains IN PROGRESS and NOT ACCEPTED; WP12's authorized Brick export slice is verified, not the entire multi-studio WP12 package. These local/disposable results do not establish production readiness, deployment, release, or independent security assurance; Paper runtime remains inactive, OD-PAPER-05 NOT SATISFIED, OR-05 and OR-08 OPEN, and production clock FENCED.

**WP12 Brick current saved-revision export — implementation verified 2026-12-15 under OD-26:** Added a disposable-only, default-off `POST /api/v1/projects/{projectId}/exports` for `PDF` and `CSV`. It accepts only a closed `{revisionId,format}` request, uses principal-derived ownership in SQL, locks the Brick project row against concurrent save, requires the exact revision to equal the current head, and reuses the saved snapshot/fingerprint plus pinned catalogue release ID/version/digest checks. Stale owned revisions return 409; missing/foreign projects return the same safe 404. Both complete deterministic artifacts include project/revision/catalogue identity (CSV metadata preamble preserving the six-column table; PDF identity page), are generated before success headers, and are returned in memory without temporary files. Two generation slots, cancellation-aware generation, a 30-second deadline, and a 10 MiB artifact cap are configured only for the local implementation; they are not approved production resource limits. Focused PostgreSQL HTTP tests passed 13/13, service tests 5/5, gate test 1/1, and Playwright 14/14; the complete sanctioned run then passed backend 253/253, Playwright 14/14, PostgreSQL 17.12 V1–V18 validation, V1→V18 upgrade/rollback, repeat validation and cleanup 8/8. OD-07 candidate evaluation recommends 2,000 placements, 10 MiB per artifact, 30 seconds and two concurrent exports per instance for further owner review; the 2,000-placement test completed both formats under 10 MiB and inside 30 seconds in one local run, and concurrency rejection was tested. Peak RSS below 70% was not measured; no candidate is owner-approved as a general or production limit. WP12 remains IN PROGRESS for other applicable studio/export work; WP11 remains IN PROGRESS and NOT ACCEPTED. See the updated [WP12 section](PHASE_7_IMPLEMENTATION_BACKLOG.md#wp12-brick-saved-revision-export-readiness).

**Historical WP11 Brick-only revision-history checkpoint — 2026-12-14 (superseded by the 2026-12-15 full regression):** Added `GET /api/v1/brick/saved-configurations/{projectId}/revisions`, registered only with the `makerverse-disposable-e2e` profile and both explicit Brick persistence/history flags (default false). SQL scopes project ownership to the server principal; history orders revisions by version descending with revision ID as deterministic tie-breaker. Existing per-revision snapshot/fingerprint and exact catalogue-release integrity paths are reused. The response is an allowlist of immutable revision metadata, exact catalogue release ID/version/digest and current marker; snapshots, receipts, recovery records, configurations and caller-provided owner IDs are excluded. Foreign/missing project IDs share 404 behavior, and corruption fails closed. The Brick frontend view displays returned metadata, handles loading/empty/not-found/session-expiry/retry/safe-error states, and returns to Brick detail; it exposes no restore/edit/delete actions. Selecting a history entry reuses the existing exact-version read, confirms the selected revision ID, and has no project mutation or current-head fallback. Focused PostgreSQL coverage passed `BrickCalculationPostgresHttpIntegrationTest` 11/11 and the feature-gate test 1/1. The browser journey passed in Playwright 13/13. The full sanctioned runner at that checkpoint passed backend 241/241 and Playwright 13/13; the 2026-12-15 run above supersedes those aggregate counts. PostgreSQL 17.12 validated V1–V18, V1→V18 migration/rollback assertions and repeat-current validation passed, and all 8/8 disposable resources were removed. This is Brick-specific and does not implement shared, Paper or Book history.

**Historical WP11 metadata rename verification — 2026-12-15 (superseded by the WP12 run above):** The opted-in `PATCH /api/v1/projects/{projectId}` adapts the existing optimistic owner-scoped metadata-only rename operation. Ownership comes from the authenticated principal; `expectedMetadataVersion`, strict request fields, normalized name validation, safe 404/409/400 mapping, CSRF/Origin checks, and persistent identity rate limiting are preserved. The route requires the disposable E2E profile and a default-false server flag. The accessible frontend rename control is available only in the explicit disposable live dashboard. Focused PostgreSQL coverage passed `CursorProjectListingPostgresIntegrationTest` **15/15**, including owner/spoof isolation, metadata readback, stale-version conflict, rollback, CSRF/Origin, rate-limit enforcement, and unchanged revision/receipt state; `PaperProjectPersistencePostgresIntegrationTest` **22/22** covers concurrent renames with one winner and one conflict. `ProjectMetadataRenameFeatureFlagTest` passed **1/1**. Focused Playwright passed **14/14**, covering disabled-by-default UI, valid rename/readback, validation, stale-version safe error/reload, and no revision creation. At this rename checkpoint, the full sanctioned regression passed backend **245/245**, Playwright **14/14**, V1–V18 validation/upgrade/repeat validation, and cleanup **8/8**. The later WP12 full run above supersedes these aggregate counts; this remains valid rename-specific evidence. No project lifecycle behavior beyond metadata rename is added.

**Historical OD-25 pre-verification attempt — 2026-12-14 (superseded):** An earlier sanctioned run found two test defects (a reversed CoreSchema `NOT EXISTS` expectation and an ambiguous JsonPath matcher) and one ambiguous Playwright status locator. The CoreSchema correction now asserts no PUBLIC ACL entry; exact Brick revision-ID comparison and the reopened-message locator remain asserted. Focused PostgreSQL Brick and CoreSchema tests then passed **6/6** and **1/1** before the successful full regression above. Earlier Docker-unavailable, host-only skipped-test, and initial failed-run evidence is retained in `PROJECT_STATUS.md` and `TEST_STRATEGY.md` as historical, not current status.

**Prior full regression baseline — 2026-12-13 (superseded by latest evidence above):** Phase 4 → Milestone 7 → Step 7.1 remains IN PROGRESS, with OD-17 authorizing staged Phase 7 WP0–WP6 local/disposable nonproduction work. The prior full sanctioned runner passed backend **165/165** and Playwright **11/11**, with PostgreSQL V15 and all 15 migrations validated. At that checkpoint OR-05 remained OPEN and cursor listing was disabled; the current disposable-only listing slice is recorded above. OR-08 remains OPEN and production clock FENCED; OD-PAPER-05 remains NOT SATISFIED and Paper runtime/public endpoints inactive. The prior evidence for WP0–WP2, security and production exclusions remains applicable except for newer test counts and OD-18's explicit WP09/WP10 authorization. No production readiness, independent security assurance, physical validation or production capacity is established.

**Historical owner-decision update — 2026-12-12 (before OD-17):** OD-09–OD-13 accepted limited digital feasibility and local OR-08 evidence. At that checkpoint they did not authorize OR-09; OD-17 later supplies that authorization without changing these decisions or their limits.

**Owner decision update — OD-14–OD-16, 2026-12-13 (before OD-17):** OD-14 approves MVR-VIS-02 as design intent, OD-15 records OR-06 as not applicable to current V1, and OD-16 accepts the provisional planning estimate. This paragraph preserves the decisions as recorded before OD-17; OR-09 is now approved under OD-17 for local/disposable Phase 7 implementation only.

**Phase 7 readiness work — 2026-12-13 (before OD-17):**A source-grounded privacy inventory for the implemented backend identity, session, token/outbox, rate-limit and private project/revision/receipt/recovery data is recorded in `SECURITY_DESIGN.md`. This does not establish complete V1 privacy evidence, legal review, deployed backup/operator controls or production readiness. No code or test result changed in that readiness increment. OR-08 remains OPEN. OD-17 subsequently authorized staged local/nonproduction Phase 7 implementation; production deployment/release remain unauthorized.

**Owner authorization and execution update — OD-17, 2026-12-13:** OR-09 is APPROVED for staged WP0–WP6 local/disposable nonproduction implementation. Authenticated account/session workflows are verified locally, including concurrent reset-token redemption; WP1 architecture boundaries have a test guard; pure Paper solid/net/marking/assembly/measurement/derivation/layout/assessment and single-sheet SVG ZIP/PDF evidence (41/41 focused) is included in the full **151/151** backend / **11/11** Playwright run. Production deployment/release remain unauthorized; OR-08 remains OPEN, production clock remains FENCED, and separately gated capabilities remain excluded. The latest full-run evidence is recorded in `PROJECT_STATUS.md` and `TEST_STRATEGY.md`.

**Historical focused V13 deletion and receipt-retirement verification — 2026-12-12 (superseded by the 2026-12-15 V18 full regression above):** Separate sanctioned PostgreSQL filters passed `PaperProjectPersistencePostgresIntegrationTest` **14/14**, `CoreSchemaPostgresIntegrationTest` **1/1**, and `PostgresMigrationUpgradeIntegrationTest` **1/1**; each had zero failures, errors, or skips. Fresh E2E databases applied/validated V1–V13 and reported schema V13 current. The upgrade test applied V2–V13 (12 migrations) after a V1 baseline, preserved legacy V1 data, validated final V13, and passed its intentional rollback assertion. The Paper test verifies private deletion and retirement behavior, including owner/confirmation/stale-version checks, atomic recovery evidence, receipt expiry and bounded cleanup. All three disposable Compose projects were cleaned successfully. This does not replace the latest full regression above: the V1–V12 full run at that checkpoint was 89/89 backend and 9/9 Playwright; it is superseded by the 2026-12-15 V18 full regression above. No full V13 suite or Playwright result was established at that V13 checkpoint.

**Historical focused V14 revision-age cleanup verification — 2026-12-12 (superseded by the 2026-12-15 V18 full regression above):** `PaperProjectPersistencePostgresIntegrationTest` passed **15/15** and `CoreSchemaPostgresIntegrationTest` passed **1/1**, with zero failures, errors or skips, using the sanctioned runner. Both fresh databases applied V1–V14 and cleaned their disposable resources. The Paper test verifies bounded, repeatable removal of non-current revisions at the approved 365-day cutoff, preservation of just-inside and current revisions, unchanged project head and `PRUNED` recovery evidence. CoreSchema checks runtime execution and PUBLIC denial. V1→V14 upgrade verification remains blocked: after its stale V13 migration-count assertion was corrected, the sanctioned rerun stopped at Docker preflight with `Endpoint ccessDenied` before Compose creation. The preceding pre-correction run failed that stale assertion and is not a pass. No V14 full regression or Playwright result is claimed. At that checkpoint, the full run was 89/89 backend and 9/9 Playwright; the 2026-12-15 V18 full regression above supersedes it. At that V14 checkpoint, the 100-revision cap and its live-receipt interaction were still outstanding; the V15 implementation and verification above now cover both.

**Historical verification checkpoint — 2026-12-11:** The earlier full run passed 70/70 backend and 9/9 Playwright through V1–V11. A subsequent focused attempt passed runner safety checks but stopped at Docker preflight; no PostgreSQL setup occurred. The then-current host result was 78 tests (54 passed, 0 failed, 0 errors, 24 PostgreSQL-gated skipped). That attempt predates the later full-regression baselines above and is not the current verification status.

[Owner review package](OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md) · [Studio feasibility](STUDIO_FEASIBILITY_READINESS.md) · [Independent re-audit checklist](OD_R3_OD_R4_FINAL_REAUDIT_CHECKLIST.md).

### Foundation closeout evidence — 2026-12-02

- At the time of foundation verification, a literal clean Git checkout was unavailable because the workspace had no `.git` metadata. OD-R5 was later approved and Git initialized locally in the existing root; the repository still has no commit, so prior fresh-source-copy results remain distinct from clean-checkout evidence. Frontend `npm ci` installed 48 packages with 0 audit findings, `npm run test:unit` passed 3 tests, and `npm run build` passed; backend `mvn -B clean package -Dskiptests` compiled test sources and packaged successfully.
- Backend verification: `docker compose --profile tests run --build --rm backend-tests` completed with **8 tests passed, 0 failures, 0 errors, 0 skipped**, using the running PostgreSQL service. It includes three validation/error API tests, existing health/error tests, and the PostgreSQL migration/core-table/runtime-grant test. It does **not** test project repository operations, ownership isolation at repository level, or concurrent revision writes because no repository/persisted studio configuration contract is approved.
- `npm run test:unit` passed **3/3** API-client tests. `npm run build` passed. `npm run test:e2e` passed **6/6** against the rebuilt Compose app, including the live health proxy and simulated 503 state, prototype routes, responsive layouts, keyboard/focus and console/page-error checks. Compose rebuilt and started the app/frontend; backend health was healthy and the frontend served the test suite.
- API validation now maps malformed JSON, bean-validation failures and an unknown enum to safe RFC 9457 `400 VALIDATION_FAILED` responses with trace IDs. Field validation returns generic JSON-pointer errors; parser messages and submitted payload contents are not echoed. No application route or studio behavior was added.
- **T02 remains in progress.** [Runtime verification](RUNTIME_PREREQUISITE_VERIFICATION.md) records the local image pins, passing capture and database checks, isolated Boot 4.2.0 gate, and subsequent main-workspace adoption and verification. OD-R5 is complete. Literal clean-checkout evidence still requires a separate owner-controlled commit.
- **T03 remains in progress.** OD-R3 approves the typed registry direction with edits. Finalize and review routes, schemas, capabilities, draft rules, version handling, and exact errors before implementation.
- **T04 remains in progress.** OD-PAPER-01–08 (2026-12-11) approve the bounded Paper identity, empty draft, SAVE contract, layout rules, Paper-only relational persistence, and unchanged fingerprint fixtures. Private CREATE, SAVE, canonical readback, resource compatibility, recovery, raw-input fixture behavior, and private COPY persistence scenarios are covered in the latest successful 212/212 backend regression on disposable PostgreSQL through V16; `PaperProjectPersistencePostgresIntegrationTest` passed 22/22. No separate focused COPY count is claimed. COPY remains private and unavailable through public routes/runtime; no activation is claimed. The remaining Step 7.1 scope and OD-PAPER-05 activation evidence are tracked in [PROJECT_STATUS.md](PROJECT_STATUS.md); runtime remains inactive. Book/Brick persistence and the full Paper workflow remain out of scope here.
- **T05 remains in progress:** Vitest 5.1.2 is selected for the open Vite-aligned unit-test slot; API-client mapping/error tests pass and Playwright remains separate. Unit coverage for future loading/conflict and full accessibility component behavior is not claimed.
- PostgreSQL remains internal to Compose after the host denied binding port 5432. Existing runtime pins remain in place until the approved OD-R2 conditions are met.
- OD-R1–OD-R4 are **APPROVED with edits**. See the [owner decision register](OWNER_DECISIONS_REQUIRED.md) for conditions and the [owner decision implementation plan](OWNER_DECISION_IMPLEMENTATION_PLAN.md) for evidence requirements. Implementation requires separate authorization.
- No repository document containing an “Option 3” scaffolding acceptance matrix was located. The closeout maps the owner’s explicit current request and T02–T05 criteria only; it does not infer an unseen acceptance list.

## Decision summary

The approved three-studio V1 does not fit in 65–85 hours. Product Decisions PD-043 and the current planning estimate explicitly reject that assumption. OD-16 accepts the provisional full-V1 planning baseline of 200–300 focused hours plus 25% contingency, or 250–375 hours total. At the documented capacity, that is an indicative 12–23 weeks if 65–85 focused hours per 28-day period continues. This is a planning baseline, not a delivery commitment; reforecast if implementation evidence materially changes its assumptions. User research and recruitment are not included because participant observation is not a V1 acceptance prerequisite under the approved AI-only model.

Use the 28-day window to validate the highest-risk technical approaches, establish a small shared foundation, and produce a reviewable internal prototype package for Paper, Book, and Brick. Do not call that package V1, invite users to rely on it, or count it as satisfying the studio acceptance criteria. The [Release Criteria](RELEASE_CRITERIA.md) makes the distinction explicit.

The task baseline uses 55 developer hours plus one 10-hour contingency reserve, for a 65-hour baseline ceiling. Optional extensions add 20 task hours. At the 85-hour maximum, the same 10-hour reserve remains available: 55 baseline task hours + 20 extension task hours + 10 contingency hours = 85. There is no second reserve. Do not spend contingency on new features. Task hours include the focused tests and integration listed in [Task Breakdown](TASK_BREAKDOWN.md); they do not cover full-V1 regression, production readiness, or user studies.

## Capacity and planning assumptions

- The current request provides 65–85 hours for 28 days. Use 65 hours as the baseline ceiling (55 task + 10 reserve) and 85 hours as the maximum (55 baseline task + 20 optional task + the same 10 reserve). No additional reserve is included beyond 85 hours.
- This differs from the earlier provisional 5–10 hours per week in PD-048. This plan uses the newer, explicit 28-day capacity only. Reconcile the sustained post-sprint rate before publishing a delivery date.
- Treat the OD-16 250–375-hour estimate as an accepted provisional planning range, not a promise. Reforecast when implementation evidence materially changes its assumptions; do not reopen the accepted baseline without such evidence.
- The AI-only analytical and software-acceptance gates in [Differentiation Hypotheses](DIFFERENTIATION_HYPOTHESES.md) are prerequisites to V1 acceptance. Human user desirability and market fit remain unvalidated and are not V1 claims. This developer-hour budget does not establish that the digital acceptance gates are complete.
- Candidate request, pagination, placement, and export limits in [Owner Decisions](OWNER_DECISIONS.md) are approved for evaluation only. Their numeric values are not approved production limits.
- The durable email outbox, PostgreSQL rate-limit design, hosting, provider parameters, account deletion, and backup retention retain their documented open or proposed status.
- Server-side calculations remain authoritative. Paper, Book, and Brick algorithms stay separate. React renders server results and handles transient interaction state.

## 28-day sequence

Work in dependency order. The solo AI delivery model does not run studio production tasks in parallel. No external participants, reviewers, authors, or checkers are used. Complete internal AI analysis and automated tests where authorized; physical experiments require their own authorization.

| Days | Planned work | Hours | Exit evidence |
|---|---|---:|---|
| 1–3 | T01–T02: reconcile source documents, initialize repeatable local build and Compose services | 4 | Scope traceability, build, database and mail-capture environment are reviewable |
| 4–7 | T03–T05: backend contracts, minimal relational persistence setup, frontend shell and typed API boundary | 8 | One local same-origin development path and a documented thin contract |
| 8–10 | T06–T07: security and immutable-save feasibility spikes | 7 | Recorded pass/fail evidence for the custom session approach and optimistic write path |
| 11–16 | T08: Paper geometry/net/print spike | 10 | Deterministic artifacts and measured issues for all four approved families |
| 17–20 | T09: Book calculations for both approved bindings | 6 | Reference cases for saddle-stitch and pamphlet-stitch |
| 21–23 | T10: Brick catalogue and placement/connectivity spike | 6 | Deterministic sample design, quantities, and known validation cases |
| 24–25 | T11–T12: one thin UI path per studio and export/package feasibility | 5 | Prototype can render or inspect all studio results; files are checked for completeness |
| 26–28 | T13–T14: integration, test evidence, security review notes, and handoff | 9 | Results, failures, remaining gates, and revised estimate are recorded |
| **Baseline task effort** |  | **55** |  |
| Contingency reserve | Integration defects, toolchain friction, or one focused experiment rerun | **10** | Requires no new product scope |
| **Baseline ceiling** |  | **65** |  |
| Capacity-dependent extensions T15–T18 | Deeper prototype cases and test harness work, only if hours are actually available | **20** | Bring total task effort to 75 hours |
| Additional contingency on extended plan | **None**; the baseline 10-hour reserve is shared with the extended plan | **0** |  |
| **Maximum ceiling** | 55 baseline task + 20 extensions + 10 shared reserve | **85** |  |

The detailed task estimates, dependencies, acceptance criteria, target modules, tests, and risks are in [Task Breakdown](TASK_BREAKDOWN.md). If work slips, stop at the current exit criterion, record the evidence, and replan. Do not omit a studio silently to preserve the calendar date.

The dependency ordering is coherent for a solo developer: scope/build and shared boundaries precede the dependent platform and studio spikes; independent studio algorithms precede cross-studio integration; integration precedes handoff. The estimates are aggressive and only credible for bounded feasibility evidence, not full implementations. T02 (two-hour local build), T06 (four-hour custom-session spike), T08 (ten-hour four-family geometry/unfolding and print check), T12 (three-hour export probe), T13 (six-hour integration/regression/manual check), and T14 (three-hour clean handoff) are low-confidence estimates. If a task cannot meet its evidence criterion within its estimate, record a failed/incomplete gate and replan; do not cut tests or claim completion. The budget has no separate overrun reserve beyond the single ten hours shown above.

## Critical path

```mermaid
flowchart LR
  Scope[Owner-approved scope and source reconciliation] --> Build[Build and local services]
  Build --> Contract[Shared API and studio contract]
  Contract --> Persistence[Revision and concurrency spike]
  Contract --> Paper[Paper geometry and print spike]
  Contract --> Book[Book binding spike]
  Contract --> Brick[Brick catalogue and validation spike]
  Persistence --> Integration[Thin UI and API integration]
  Paper --> Export[Export feasibility]
  Book --> Export
  Brick --> Export
 Integration --> Verification[Automated and manual verification]
  Export --> Verification
  Verification --> Estimate[Evidence review and full-V1 re-estimate]
```

The critical path is contract and input reconciliation → repeatable local build → shared contract/persistence/security feasibility → studio spikes → export/integration evidence → re-estimate. Paper geometry, net unfolding, print-scale accuracy, and export completeness are first-priority feasibility work; later UI work cannot compensate for an invalid net or wrong print scale. Book binding assumptions and Brick catalogue usefulness, connection rules, and inventory behavior are separately assessed and can independently block their studio gates. Session integration, export resource limits, and database contention can block shared readiness.

## Early validation and shared blockers

Use the [read, replay and recovery contract](OD_R3_OD_R4_READ_REPLAY_RECOVERY_CORRECTIONS.md) before approving dependent shared tasks. Verify decoder coverage, trusted-time receipt recovery and export precedence after authorization. Preserve Paper → Book → Brick and 28 days / 65–85 hours.

Use the [6.18 review package](OD_R3_OD_R4_FINAL_TARGETED_CORRECTIONS.md) for the next contract review. Schedule PostgreSQL deadline/pin interleavings and strict input/fixture verification only under applicable approvals. Preserve Paper → Book → Brick and the 28-day / 65–85-hour capacity baseline.

The [targeted correction package](OD_R3_OD_R4_TARGETED_CORRECTIONS.md) feeds the next independent documentation review. Prioritize shared recovery/pin tests, migration-fence checks and wire/fixture verification only after the applicable approvals. Paper → Book → Brick priority, the 28-day / 65–85-hour baseline and all feasibility, user, visual and separate production gates remain in force.

Review the [remediated OD-R3/OD-R4 contract sequence](OD_R3_OD_R4_REMEDIATION_PLAN.md#implementation-readiness-and-review-order) before implementing dependent work. Approve expanded vectors before canonicalizer work. The 28-day / 65–85-hour baseline and product and owner gates remain in force.

- **Paper (first priority):** test deterministic face adjacency and unfolding, net connectivity/overlap, tab/mark mapping, fit, exact physical dimensions at print scale, and complete multi-sheet PDF/SVG ZIP output before building an editor. T08/T12 are baseline blockers; T15 deepens rather than substitutes for these minimum checks.
- **Book:** compare both binding paths against independent page-order, signature, blank-page, staple/hole, material, and cover/spine references.
- **Brick:** test catalogue representation, placement identity, connection/collision/disconnection, quantities, and whether the generic parts map to a real use case.
- **Exports:** prioritize Paper/Book PDF and SVG ZIP completeness, manifest, print-scale accuracy, and failure cleanup in the baseline. Keep synchronous generation provisional and record timing/memory observations; the production workload gate remains open.
- **Sessions:** test custom Spring Security persistence without `HttpSession` or `JSESSIONID`; verify CSRF, rotation, expiry, reset revocation, and concurrent devices.
- **Shared platform:** API validation boundaries, canonical fingerprints, versioned project saves, conflict recovery, template provenance, and the error envelope affect all studios.
- **Unresolved inputs:** numeric domain bounds, profile/catalogue entries, Brick rotation and connection rules, and API candidate limits need product or feasibility decisions before final contracts are frozen.

The owner-approved AI-only V1 acceptance decision replaces the former participant gates with documented AI-assisted analysis, synthetic scenarios, automated usability/accessibility checks, and reproducible software verification. It does not validate human desirability, learnability, preference, or market fit. The prior participant schedules and thresholds are retained as historical, inactive records; no recruitment or user session is authorized.

## Review focus

- Paper dimensions that create degenerate solids, disconnected nets, or print-scale errors. test in T08 and extend in T15.
- Book page counts and binding profiles that duplicate/omit pages or place staple/sewing marks incorrectly. test in T09 and extend in T16.
- Brick placements with unknown catalogue references, unsupported orientations, collisions, or absent inventory. test in T10 and extend in T17.
- Concurrent or replayed writes, cross-owner access, and session/CSRF/reset edge cases. test in T06 and T07.
- Export failures that could return partial files, omit sheets/pages, expose unsafe ZIP paths, or exceed resource bounds. test in T12 and T13.

## Parallelization

The baseline assumes one developer, so implementation tasks are sequential. If another qualified contributor becomes available, the domain spikes T08, T09, and T10 can run in parallel after T03 defines the shared boundary. Keep each algorithm in its studio module and integrate through the same contract. Independent review of API/security contracts, participant recruitment, and physical-print testing can also proceed concurrently. Parallel work does not reduce integration or verification hours.

## Release strategy

### Minimum viable milestone: internal feasibility package

 t 65 hours, provide a local-only, non-production feasibility package with:

- A reproducible repository build and local Docker Compose services.
- A narrow backend studio contract, API error shape, and persistence/security investigation artifacts.
- Separate, deterministic feasibility prototypes for Paper, both Book binding types, and Brick. Each studio is visibly represented in the prototype and its results are labeled as experimental.
- A thin React view that can inspect prototype outputs for all three studios where T11 is completed.
- Test fixtures, measured failures, sample generated files where the export spike succeeds, and a revised estimate.

This milestone has no public accounts, production authentication, complete save/reopen workflow, full editor, full example set, production export guarantees, hosted deployment, or user-release claim. It cannot be used to complete the PRD acceptance workflows. T02–T14 describe local foundation, spikes, and disposable prototypes. The 2026-12-02 request authorized foundation work; the 2026-12-06 decision authorizes only disposable software feasibility prototypes T08–T10. The 2026-12-10 acceptance decision permits synthetic/AI-assisted software evaluation but does not authorize physical experiments, production integration, Phase 7, or production studio implementation. Production implementation remains gated on the revised digital acceptance criteria, operational/security readiness, reviewed estimate, and separate explicit Phase 7 authorization. Report failures and limitations; do not substitute mocks or make physical/user claims.

### Target release: complete approved V1

The target is the full approved product, not a smaller set of studio stubs:

- Paper: all four supported model families, complete configurable nets, validation, estimates, mapped instructions, required examples, 2D/3D inspection, and physically verified PDF/SVG output.
- Book:  5/ 6/custom within approved bounds, 8–64 printed pages in multiples of four, both binding methods with distinct rules, materials, instructions, examples, and PDF/SVG outputs.
- Brick: bundled generic catalogue, all approved editing and validation interactions, inventory behavior, three working examples, staged PDF instructions, and CSV parts list.
- Shared platform: verified registration and email flows, authentication and authorization, owner-isolated projects, autosave/status/retry, immutable revisions, conflict recovery, dashboard, deterministic templates/suggestions, validation, construction instructions, exports, accessibility alternatives, tablet workflows, and security controls.
- Release gates: revised AI-only digital acceptance evidence, technical-feasibility evidence, complete test strategy, same-origin packaged deployment, operational choices, and ASVS applicability/evidence. Physical-dependent claims require appropriate physical evidence or explicit limits/disclosure. Human desirability/market-fit evidence is not part of V1 acceptance and must not be claimed. Do not claim formal conformance without evidence.

OD-16 accepts the provisional estimate of 200–300 focused development hours plus 25% contingency (250–375 total), indicative of 12–23 weeks at 65–85 focused hours per 28-day period. It is a planning baseline, not a commitment; reforecast if implementation evidence materially changes its assumptions. Participant observation is not a V1 acceptance prerequisite, and no external research/recruitment delay is included.

### Stretch goals

Stretch work begins only after the target release criteria pass and the owner approves it. Candidate future work includes deferred Paper families, advanced binding types, broader Brick catalogue coverage, collaboration, offline mode, or future studios. None is included in the 28-day baseline or required to make V1 appear complete. Do not move an approved V1 requirement into stretch.

## If the schedule falls behind

First use the contingency reserve, then defer capacity-dependent extensions T15–T18. Those extensions deepen feasibility evidence; deferring them leaves the corresponding evidence gate open and does not remove product behavior from V1. Extend the schedule or re-estimate the target if a core spike fails.

 ny user-facing reduction requires explicit owner approval and updates to PRD, SPEC, PRODUCT_DECISIONS, and the acceptance matrix. Consequences include:

- **Release Paper only:** Book and Brick users cannot perform their accepted workflows; the three-studio product proposition and V1 acceptance fail.
- **Drop a Paper family:** users cannot create that supported model; Paper V1 acceptance fails.
- **Offer only one Book binding:** users lose either stapled saddle-stitch or sewn pamphlet-stitch planning and the related construction outputs; Book acceptance fails.
- **Limit Brick to a viewer or omit connection, collision, inventory, or stages:** users cannot complete the accepted editing, validation, material, or instruction workflow; Brick acceptance fails.
- **Defer optional inventory comparison:** users still see required counts but cannot compare their available and missing part/color stock. Although inventory is optional in the product flow, changing its release inclusion still requires an explicit scope decision and updated acceptance record.
- **Defer production exports or authentication:** users cannot complete the hosted, persistent, printable end-to-end workflows; this is not a releasable V1.

The recommended response to a failed estimate is to extend the schedule or add reviewed capacity, not to claim a reduced product satisfies the approved acceptance criteria.

## Phase 7 and Step 7.1 boundary

The dependency-ordered Phase 7 implementation backlog is in [`PHASE_7_IMPLEMENTATION_BACKLOG.md`](PHASE_7_IMPLEMENTATION_BACKLOG.md). OD-17 explicitly authorizes staged WP0–WP6 locally; OD-18 separately authorizes private WP09 Book and WP10 Brick after Book acceptance, without the Paper runtime gate. Neither decision authorizes production deployment/release or other separately gated capabilities. The Step 7.1 sequence remains distinct in [`TASK_BREAKDOWN.md`](TASK_BREAKDOWN.md#step-71-sequence).

This plan remains the V1 planning baseline. Shared application foundation authorization is recorded in [Implementation Readiness](IMPLEMENTATION_READINESS.md). The owner separately approved disposable T08–T10 feasibility tooling on 2026-12-06; see [OWNER_DECISIONS_REQUIRED.md](OWNER_DECISIONS_REQUIRED.md#separate-scope-decision-t08t10-disposable-feasibility-prototypes). OD-17 subsequently authorized staged local/disposable Phase 7 implementation. Paper, Book, and Brick implementation may proceed in the approved order within that scope, retaining each studio's digital-feasibility, security/privacy/accessibility/operational, capacity, and applicable physical-claim boundaries; production deployment/release remain separately gated. The owner-approved AI-only acceptance model replaces participant observation with documented AI-assisted analysis and reproducible software verification; no human-validation claim is permitted.

## Milestone 6.41 disposition

This dated Milestone 6.41 disposition is historical and is superseded for scope interpretation by the current owner-selected Phase 4 / Milestone 7 / Step 7.1 hierarchy above. OR-01–OR-05 remain resolved under delegation; OR-06–OR-09 retain their registered states. Apply internal security findings, database evidence, and contracts to the relevant implementation tasks, rather than treating later Phase 7 or studio gates as blanket prerequisites to starting Step 7.1. No Phase 7 or studio implementation authorization is implied.

## V1 acceptance closure

Continue local evidence automation and verification under the approved AI-only model. Target evidence, owner decisions, Paper activation, shared implementation and release remain separately authorized. The [external closure package](V1_EXTERNAL_CLOSURE_PACKAGE.md) identifies the dependencies and procedures.
