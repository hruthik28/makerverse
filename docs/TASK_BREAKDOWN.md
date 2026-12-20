# MAKERVERSE Task Breakdown

## Acceptance automation

The local automation work is tracked through [V1 acceptance automation](V1_ACCEPTANCE_AUTOMATION.md) and the [operational checks](OPERATIONAL_READINESS_AUTOMATION.md). The [blocker register](closure/BLOCKER_REGISTER.md) retains the existing owner and target closure requirements.


**Status:** 28-day feasibility/readiness estimates retained; shared foundation scaffolding was authorized on 2026-12-02 and disposable T08–T10 software tooling was separately approved on 2026-12-06. The bounded prototype/test/artifact subdeliverables are recorded in [FEASIBILITY_RESULTS.md](FEASIBILITY_RESULTS.md); the full T08–T10 acceptance criteria and F-01–F-03 gates remain open.
**Execution hierarchy:** Phase 4 — Parallel full-stack implementation → Milestone 7 — Backend, database and authentication → Step 7.1 — Backend and database implementation. The separately named Phase 7 is a later eligibility/release gate; its NOT READY / OR-09 status is not a Step 7.1 entry gate. Step 7.1 is currently IN PROGRESS; see the latest dated evidence in `PROJECT_STATUS.md`. No Phase 7 authorization is implied.
**Estimate rule:** Task hours include the focused tests, integration, and manual checks listed for that task. Baseline task effort is 55 hours. A single 10-hour contingency reserve brings the baseline ceiling to 65 hours. Optional extension effort is 20 hours. The 85-hour maximum is 55 baseline + 20 optional + the same 10-hour reserve; there is no additional reserve. Estimates are for feasibility/readiness prototypes, not production implementation or full V1 verification.

Task paths below are planned locations under the approved `frontend/` and `backend/` roots. The owner-requested UI prototype is preserved under `frontend/`; it now calls the real health endpoint through the Vite proxy and provides the T05 shell/API-boundary evidence only. It does not implement project or studio APIs/workflows. Task completion still depends on each recorded acceptance criterion; production studio work remains gated.

**Foundation acceptance update (2026-12-02):** At the time of source-snapshot verification the supplied workspace had no `.git` metadata; OD-R5 has since been approved and Git initialized in the existing root on `master`, without a remote, commit, or staged files. A clean checkout is still unavailable. Frontend `npm ci`, 3 Vitest unit tests, and build passed; backend `mvn -B clean package -DskipTests` compiled/packaged successfully. Compose backend tests pass 8/8, including 3 API validation tests and live PostgreSQL migration/role checks. The rebuilt Compose app and preserved prototype pass 6/6 Playwright tests. T02–T05 remain in progress due unresolved mail capture/version and API/schema contracts, missing relational studio input persistence, and remaining frontend unit coverage. This is not feasibility or studio implementation evidence.

**Owner decision update (2026-12-03):** OD-R1–OD-R4 are **Approved with edits**. OD-R5 remains complete. T02–T05 remain in progress. See the [owner decision register](OWNER_DECISIONS_REQUIRED.md) for prerequisites and separate implementation authorization.

## Baseline tasks

**Separate Phase 7 readiness remains NOT READY and unauthorized.** Step 7.1 can begin; T03/T04 contract review, H7, and later studio/release evidence are not blanket prerequisites to starting the backend/database implementation. Any unresolved contract blocks only the dependent behavior. The 17 rejection fixtures remain implementation-level verification work when their API surfaces are implemented. No V1 scope or 28-day / 65–85-hour planning estimate is reduced.

<a id="step-71-sequence"></a>
## Step 7.1 — Backend and database implementation sequence

The following sequence executes Milestone 7 backend/database/authentication scope against `SPEC.md`, `ARCHITECTURE.md`, `API_SPECIFICATION.md`, `DATA_MODEL.md`, `SECURITY_DESIGN.md`, and the accepted decisions. It is not a Phase 7 release authorization and excludes production studio algorithms.

### Existing implementation map

| Requirement area | Current implementation | Status and coverage |
|---|---|---|
| Java/Spring Boot entry point and modular package base | `backend/src/main/java/com/makerverse/MakerverseApplication.java`; platform packages | Implemented foundation; preserve the modular monolith. |
| REST/validation/error foundation | `platform/api/ApiExceptionHandler.java`, `RequestTraceFilter.java`, `platform/health/HealthController.java` | Health, request tracing, validation, and safe RFC 9457 errors exist; the specified identity/project/revision/recovery APIs do not. Covered by API/health/validation unit tests. |
| PostgreSQL/Flyway | `backend/src/main/resources/db/migration/V1__core_schema.sql` through `V3__restrict_runtime_role_grants.sql`; `platform/persistence/FlywayMigrationRunner.java`; Compose profiles | Core schema and role setup exist. M6.46 contains real PostgreSQL 17.12 fresh/upgrade and 13/13 DB-profile evidence. Current Docker daemon access is denied; no new live DB claim is made. |
| Current tests | `backend/src/test/java/com/makerverse/platform/` | Six test classes cover health, error/validation, core schema, and migration upgrade. Current host `mvn verify`: 13 discovered, 11 passed, 2 PostgreSQL-gated skipped. |
| Authentication, project/revision, recovery/cursor, studio behavior | No production modules or routes in current backend source | Step 7.1 implementation work, not preconditions to beginning Step 7.1. Production studio algorithms remain out of this step. |

`SPEC.md`, `ARCHITECTURE.md`, `API_SPECIFICATION.md`, and this repository’s `AGENTS.md` govern scope and implementation. `TECH_STACK.md` and `ARCHITECTURE_DECISIONS.md` retain a specific pre-use verification requirement for the proposed custom Spring Security `SecurityContextRepository` or equivalent; complete that check before depending on it in the authentication path, not as a blocker to the backend/database foundation sequence.

### OR gate classification for Step 7.1

| Gate | Recorded status | Step 7.1 classification |
|---|---|---|
| OR-01–OR-05 | Resolved under 2026-12-04 delegation | Binding implementation rules and verification tasks, not entry blockers. OR-05 key/provider activation details remain at the applicable security boundary. |
| OR-06 | Conditional | Legacy-data preflight applies before migrating an actual legacy source. No legacy source is established by the current repository; this is not a blanket Step 7.1 start gate. |
| OR-07 | Pending evidence | Digital studio compatibility and production workload evidence; later studio/release gate, not a backend implementation start gate. |
| OR-08 | Internal AI-assisted review authorized, incomplete | Review and remediate findings as the relevant backend surfaces are implemented. Its incomplete status is not a blanket entry gate; do not claim review completion. |
| OR-09 | Not authorized | Separate Phase 7 authorization only. It remains required for that later phase and does not prohibit Step 7.1 under the owner-selected hierarchy. |

| Order | Work | Dependencies / gate | Acceptance evidence |
|---|---|---|---|
| 1 | Freeze the Step 7.1 requirement-to-code map; reuse the existing Java 21/Spring Boot modular monolith and `platform` foundation. | Current specs and decisions; no Phase 7 gate. | Each requirement maps to a package, API/data contract, test, or an explicit later dependency; no duplicate foundation. |
| 2 | Complete backend module boundaries and REST conventions for platform, identity, project/revision, and later studio API modules. | Route/schema/error contracts required for each surface; unresolved items fence only that surface. | Package boundaries, versioning, request correlation, authorization hooks, and error precedence match approved architecture/API contract. |
| 3 | Configure PostgreSQL connection profiles and least-privilege runtime/migration roles. | Existing Compose and credential injection; no committed secrets. | Local clean start; connection/readiness checks; role separation and privilege tests. |
| 4 | Implement and validate Flyway schema evolution and repository persistence. | Approved data model; OR-06 legacy-data preflight applies only if a legacy source exists or is supplied. | Fresh migration and supported upgrade tests, constraints/indexes/FKs, rollback and preservation evidence. |
| 5 | Implement request validation, safe RFC 9457 errors, trace correlation, structured/redacted logging, and liveness/readiness. | API/security contracts. | Unit/API tests for malformed input, field pointers, precedence, masking, trace IDs, health dependency state, and redaction. |
| 6 | Implement identity, account lifecycle, opaque JDBC-backed sessions, CSRF/Origin controls, recovery and rate limits. | Security contracts; before using the proposed custom `SecurityContextRepository`, verify its integration strategy and relevant security tests. Provider, mail delivery, and cost parameters follow approved decisions and deployment configuration. | Authentication lifecycle, revocation, cross-instance persistence, CSRF, session fixation, rate limiting and owner-scope tests. This is implementation work, not a precondition to Step 7.1. |
| 7 | Implement project, copy, immutable revision, ownership, conflict, and recovery/cursor APIs in dependency order. | Approved API/data contracts; relevant OR-01–OR-05 dispositions and OR-08 internal findings applied at their surfaces. | PostgreSQL-backed API/integration tests for identity, replay, expiry, concurrency, ownership, migration, and recovery behavior. |
| 8 | Add backend unit, integration, migration, security-regression, and API acceptance suites; run the complete verification command. | Corresponding implementation packages and isolated PostgreSQL. | Java 21 Maven `verify`; PostgreSQL-profile tests and current acceptance matrix run without silent skips for the applicable surfaces; live API/browser verification before declaring API/UI tasks complete. |

Suggested baseline command (direct JDK 21 avoids the PATH Oracle Java shim observed in this environment):

```powershell
# Set JAVA_HOME to your JDK 21 installation.
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
& 'mvn' -f backend\pom.xml -B verify
```

This command establishes the baseline for current backend code. PostgreSQL-gated tests must also run against the isolated real PostgreSQL service as recorded by the existing Milestone 6.46 evidence; a Maven skip is not a pass.

[Owner review package](OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md) · [Studio feasibility](STUDIO_FEASIBILITY_READINESS.md) · [Independent re-audit checklist](OD_R3_OD_R4_FINAL_REAUDIT_CHECKLIST.md).

### T01 — Reconcile scope and implementation inputs

- **Description:** Create a requirement-to-task traceability sheet, list unresolved product inputs, and reconcile conflicting status text before implementation starts. Treat OWNER_DECISIONS and accepted ADRs as current for their explicit decisions. In particular, reconcile stale ADR approval-needed bullets for the approved session/revision values and discovery-era SPEC wording that still calls conflict recovery open. Record the PD-048 weekly-capacity mismatch without changing the decision record.
- **Dependencies:** None.
- **Estimate:** 2 hours.
- **Priority:** P0.
- **Acceptance criteria:** Every PRD/SPEC/PRODUCT_DECISIONS acceptance criterion maps to a later target task or release check; the 28-day internal milestone is distinguished from V1; all open inputs and owner approvals are recorded; no V1 requirement is silently reduced.
- **Files/modules:** `docs/IMPLEMENTATION_PLAN.md`, `docs/TASK_BREAKDOWN.md`, `docs/RELEASE_CRITERIA.md`; review `docs/ARCHITECTURE_DECISIONS.md`, `docs/SPEC.md`, `docs/OWNER_DECISIONS.md`, and `docs/OPEN_QUESTIONS.md`.
- **Required tests:** Documentation cross-reference and acceptance-traceability review; owner review of any conflicting approved record before changing its status.
- **Technical risks:** Stale decision status can cause developers to implement an obsolete auth/session policy or omit conflict recovery.

### T02 — Establish a reproducible local build

> T02 remains **in progress**. The Mailpit and PostgreSQL pins and local capture check passed. Boot 4.2.0 passed isolated compatibility and was then adopted and verified in the workspace with fresh and copied PostgreSQL volumes, backend tests and live browser tests. Literal clean-checkout evidence still needs a separate owner-controlled commit. See the [runtime verification record](RUNTIME_PREREQUISITE_VERIFICATION.md).

- **Description:** Create the Vite/React/TypeScript and Java 21/Spring Boot/Maven roots, lock dependency graphs, and bring up PostgreSQL plus safe mail capture in Docker Compose. Keep local secrets generated and local-only.
- **Dependencies:** T01.
- **Estimate:** 2 hours.
- **Priority:** P0.
- **Acceptance criteria:** A clean checkout can build frontend and backend and start the local service set using documented commands; no production secret is committed; no Supabase, RLS, Redis, or unrelated service is added.
- **Files/modules:** `frontend/package.json`, lockfile, Vite/TypeScript config; `backend/pom.xml`; root Docker Compose and ignore/config examples; `docs/TECH_STACK.md` only if a stack detail needs an owner-reviewed clarification.
- **Required tests:** Clean dependency install, frontend build, Maven build, Compose health/readiness, and mail-capture delivery smoke check.
- **Technical risks:** Build toolchain, package-inclusion, or local mail behavior may consume more time than estimated; no source currently exists to confirm conventions.

### T03 — Define the backend platform and studio boundary

The [remediated studio API contract](API_SPECIFICATION.md#studio-apis) contains shared protocol, compatibility and recovery rules. T03 remains in progress until owner review, versioned studio inputs, and implementation verification. See the [audit disposition](OD_R3_OD_R4_REMEDIATION_PLAN.md#finding-dispositions).

> Foundation update (2026-12-02): three new tests pass for malformed JSON, Bean Validation field errors, and an unknown studio enum. The global handler returns safe RFC 9457 `VALIDATION_FAILED` details and trace IDs without parser/input leakage. T03 remains **in progress**: typed studio registrations and unknown schema-version behavior depend on an API contract still marked proposed and unresolved version/schema/capability decisions.

- **Description:** Implement the smallest Spring MVC shell, RFC 9457 error envelope, request correlation, configuration validation, and typed studio contract. Keep shared orchestration free of studio calculations.
- **Dependencies:** T02.
- **Estimate:** 3 hours.
- **Priority:** P0.
- **Acceptance criteria:** Health/readiness and one versioned API route run; malformed input returns a stable safe problem response with trace ID; Paper, Book, and Brick can be registered behind separate studio interfaces without cross-studio imports.
- **Files/modules:** `backend/src/main/java/.../platform/api`, `platform/config`, and `platform/studio`; `backend/src/test/java/.../platform`.
- **Required tests:** JUnit MVC tests for success, malformed JSON, unknown enum/schema version, safe error shape, and trace ID; contract tests for the three studio registrations.
- **Technical risks:** An over-general interface could force unlike algorithms into one model; keep the contract limited to configuration, validation/derivation, templates, and export capability.

### T04 — Create the persistence foundation

OD-PAPER-01–08 approve the Paper-only initial-project tuple, exact empty draft, relational mapping, fingerprint contract, SAVE input contract and deterministic layout-fit contract. T04 remains in progress. V6–V8 CREATE persistence/recovery has passed its prior sanctioned PostgreSQL workflow. The private SAVE service, V9 receipt/profile migration, and SAVE intent/recovery are drafted. OD-PAPER-08 layout generation and fit have focused host coverage for all four families, tab/fold topology, area, overlap rejection, orientation/rotation, margins, non-fit and zero-area findings. Latest host Maven reports 65 tests: 49 passed, 0 failed/errors and 16 PostgreSQL-gated skipped; focused layout suite reports 5/5. Added a genuine commit-success/lost-ack SAVE reconciliation/replay integration test; it remains skipped without PostgreSQL. Binary64 and Java2D boundary limitations are documented with an adaptive-precision exact-predicate correction proposal. PostgreSQL layout/SAVE/migration assertions, Playwright and accessibility remain unverified because the sanctioned runner stopped at Docker preflight. Keep the service private and Paper runtime inactive; production lineage remains FENCED. Book/Brick and Phase 7 remain out of scope.

> Historical foundation note (2026-12-02; superseded for Paper by OD-PAPER-01–05 on 2026-12-11): PostgreSQL migration, core tables, and restricted runtime role were verified by the then-live integration test. At that time T04 repository work was blocked pending the persistence contract. The Paper-only contract is now approved and V6 implements its additive subtype schema, but repository ownership, append transaction, rollback, and PostgreSQL concurrency tests remain outstanding. Book/Brick remain deferred.

- **Description:** Add Flyway and Spring JDBC conventions plus the minimum account/project/revision schema needed to exercise ownership and immutable compare-and-append saves. Do not attempt the complete final schema in this spike.
- **Dependencies:** T02, T03.
- **Estimate:** 3 hours.
- **Priority:** P0.
- **Acceptance criteria:** A clean PostgreSQL database migrates; a runtime DML identity is distinct from the migration identity; the repository can create an owner-scoped project and append a revision transactionally; domain fields remain relational and JSONB stays schema-versioned and bounded.
- **Files/modules:** `backend/src/main/resources/db/migration`, `backend/src/main/java/.../platform/persistence`, `backend/src/test/java/.../platform/persistence`, local Compose database grants.
- **Required tests:** Flyway clean migration; JDBC integration tests for foreign keys, unique versions, transaction rollback, and owner-scoped lookup; test that runtime credentials cannot execute DDL.
- **Technical risks:** The approved full data model is wider than this slice. Do not call this schema complete or use a prototype migration as production-ready.

### T05 — Build the frontend shell and typed API boundary

> Foundation update (2026-12-02): selected Vitest 5.1.2 for the open Vite-aligned unit-test slot. Three tests pass for health response mapping, HTTP error safety, and unexpected successful payloads. The test directory is separate from Playwright; all six existing browser checks still pass against the rebuilt Compose app. T05 remains **in progress** for broader unit-level loading/accessibility/text behavior coverage; current project/save/conflict states remain prototype-only.

- **Description:** Create the same-origin React shell, route/layout structure for Dashboard and three studio workspaces, typed API client, common error display, and a minimal accessible responsive navigation frame.
- **Dependencies:** T02, T03.
- **Estimate:** 2 hours.
- **Priority:** P0.
- **Acceptance criteria:** The app loads against the local backend through Vite proxy; all three studios have explicit routes/entry points; API errors are rendered safely; no client calculation is treated as authoritative.
- **Files/modules:** `frontend/src/app`, `frontend/src/api`, `frontend/src/platform`, `frontend/src/studios/{paper,book,brick}`; frontend unit-test configuration.
- **Required tests:** Frontend unit tests for API error mapping, loading/error state, navigation semantics, keyboard focus, and user text rendered as text.
- **Technical risks:** The full tablet editor and accessibility requirements are much larger than a shell; do not count this task as satisfying them.

### T06 — Validate the custom session integration

- **Description:** Build a narrow authentication spike with Spring Security and JDBC-backed opaque sessions, pre-auth CSRF state, exact Origin validation, token rotation/revocation, and the approved password/session parameters. Use local mail capture for token flow. Do not claim production auth from the spike.
- **Dependencies:** T03, T04.
- **Estimate:** 4 hours.
- **Priority:** P0.
- **Acceptance criteria:** Demonstrate a protected route without `HttpSession` or `JSESSIONID`; exercise approved 60-minute idle and 24-hour absolute deadlines, concurrent sessions, 256-bit session/CSRF randomness, 30-minute pre-auth/reset tokens, and reset revocation; document provider benchmark and email-outbox decisions still open.
- **Files/modules:** `backend/src/main/java/.../platform/security`, `platform/identity`; `backend/src/test/java/.../platform/security`; local mail-capture configuration.
- **Required tests:** JUnit tests for cookie flags, CSRF/Origin rejection, session rotation, logout, idle/absolute expiry, cross-device sessions, one-use reset, reset revocation, and generic registration/reset acknowledgements. No real email or production credentials.
- **Technical risks:** The custom Spring Security boundary is a documented feasibility gate; failure blocks hosted auth, not a reason to silently replace the approved model.

### T07 — Validate immutable save and conflict recovery

For T03–T05 and T07, carry the [read, replay and recovery acceptance cases](OD_R3_OD_R4_READ_REPLAY_RECOVERY_CORRECTIONS.md#acceptance-scenarios). Planned evidence covers typed reopen, receipt lock/clock, no durable side effects and ambiguous browser recovery. No implementation criterion changed status.

T03–T05 and T07 use the final [correction and test matrix](OD_R3_OD_R4_FINAL_TARGETED_CORRECTIONS.md) for future verification after authorization. Check the post-lock cutoff, exact live replay, no fresh-ID retry and independently admitted destination pins. No task is completed by this documentation work.

The [targeted acceptance matrix](OD_R3_OD_R4_TARGETED_CORRECTIONS.md#finding-by-finding-corrections-and-acceptance) adds proposed checks relevant to T03's wire behavior, T04's storage/fence, T05's response/recovery mapping and T07's transaction races. No tests ran and task status and estimates stay open as recorded.

- **Description:** Exercise owner-scoped project creation, revision append, optimistic concurrency, idempotent retry, and recovery by reload or separate copy. Use a small test configuration rather than studio-specific calculations.
- **Dependencies:** T03, T04.
- **Estimate:** 3 hours.
- **Priority:** P0.
- **Acceptance criteria:** Matching expected version appends once; stale version returns a conflict and preserves the local draft; matching idempotent retry returns the original result; copy preserves the draft as a distinct project; deletion requires explicit confirmation and does not silently discard the other version.
- **Files/modules:** `backend/src/main/java/.../platform/projects`, `platform/persistence`; `frontend/src/platform/projects`; corresponding unit/integration tests.
- **Required tests:** JUnit integration test with two concurrent writers; idempotency replay/hash-mismatch tests; frontend unit tests for conflict state, reload, copy, and retained draft.
- **Technical risks:** Revision caps and pinned-resource retention require production-safe transaction design beyond this short spike; do not claim cleanup is complete.

### T08 — Probe Paper geometry and print output

**Software-only subdeliverable (2026-12-06):** Bounded four-family candidate generator, 7 passing automated tests, and repeat-hashed PDF/SVG outputs are recorded in [FEASIBILITY_RESULTS.md](FEASIBILITY_RESULTS.md). Independent references, full printable-area/multi-sheet checks, ruler-measured print and physical builds remain outstanding; T08/F-01 is not complete.

- **Description:** First-priority technical spike. In a pure Java prototype, exercise deterministic parameter-to-solid/face-graph and net unfolding for Cuboid, Triangular Prism, Square Pyramid, and Cube. Verify connectivity, overlap/layout failure, tab/mark mapping, exact dimensions, and physical print scale. Produce representative PDF and SVG ZIP artifacts where possible; record explicit failures rather than fabricate results.
- **Dependencies:** T01–T03. Does not depend on persistence or auth.
- **Estimate:** 10 hours.
- **Priority:** P0, first domain risk.
- **Acceptance criteria:** Each of the four approved families has at least one valid fixture and one invalid/degenerate fixture; output has stable face IDs and adjacency; unfolding is connected and overlap/layout failures are explicit; geometry and physical dimensions are inspectable; at least one representative print is measured at 100% against a ruler with discrepancy recorded. This remains below F-01's two-valid-configurations-per-family and user/physical gate unless further evidence is completed.
- **Files/modules:** `backend/src/main/java/.../paper/geometry`, `paper/net`, `paper/validation`, `backend/src/test/java/.../paper`; test artifact directory outside public web assets.
- **Required tests:** JUnit deterministic-repeat, face-count/adjacency, connected unfolding, dimensions, invalid bounds, tab/line mapping, overlap/layout rejection, and golden fixtures; manual 100% print-scale ruler check on a representative artifact. Test printer scaling assumptions and record limitations.
- **Technical risks:** Net unfolding and usable tab/layout logic may exceed the estimate. A 3D render is not proof of a valid printable net. Stop and record failure rather than substitute a mock.

### T09 — Probe both Book binding calculations

**Software-only subdeliverable (2026-12-06):** Bounded 8/64-page candidate imposition for both styles, 6 passing automated tests, and repeat-hashed PDF/SVG/CSV outputs are recorded in [FEASIBILITY_RESULTS.md](FEASIBILITY_RESULTS.md). Independent references, full 8–64 profile matrix, material/blank calculations, and physical bindings remain outstanding; T09/F-02 is not complete.

- **Description:** Create pure calculation/reference cases for page, leaf, sheet, signature, blank-page, binding-mark, material, and cover/spine derivation for both binding types.
- **Dependencies:** T01–T03.
- **Estimate:** 6 hours.
- **Priority:** P0.
- **Acceptance criteria:** Saddle-stitch and pamphlet-stitch each have a distinct sample; test 8- and 64-page boundaries; all expected printed page IDs occur once; missing assumptions are surfaced rather than invented. This is not the complete valid-profile matrix required by F-02.
- **Files/modules:** `backend/src/main/java/.../book/imposition`, `book/binding`, `book/validation`; `backend/src/test/java/.../book`.
- **Required tests:** JUnit boundary and independent-reference tests for pages, signatures, blanks, staple/hole marks, materials, and deterministic output; physical assembly check only if artifacts are reliable.
- **Technical risks:** Exact signature capacities, stock, hole/staple patterns, thread, and spine assumptions remain open inputs; request product decisions where required.

### T10 — Probe Brick catalogue and placement rules

**Software-only subdeliverable (2026-12-06):** Bounded synthetic catalogue/placement evaluator, 6 passing automated tests, and repeat-hashed staged PDF/CSV outputs are recorded in [FEASIBILITY_RESULTS.md](FEASIBILITY_RESULTS.md). Independent catalogue/BOM references, all required example structures, physical mapping/build and audience validation remain outstanding; T10/F-03 is not complete.

- **Description:** Build a small versioned generic catalogue fixture and pure integer-grid placement/connection checks, with known collision, disconnected, inventory, and stage examples.
- **Dependencies:** T01–T03.
- **Estimate:** 6 hours.
- **Priority:** P0.
- **Acceptance criteria:** At least one sample structure derives repeatable placements, connection findings, and required part/color counts; zero inventory differs from unknown; a deliberately disconnected or colliding structure is not marked buildable. Record which of the three required examples the prototype can represent.
- **Files/modules:** `backend/src/main/java/.../brick/catalogue`, `brick/placement`, `brick/validation`, `brick/inventory`, `brick/instructions`; `backend/src/test/java/.../brick`.
- **Required tests:** JUnit tests for grid coordinates, supported rotations, catalogue resolution, collision/disconnection, connection compatibility, quantity aggregation, unknown inventory, and stage-to-placement identity.
- **Technical risks:** Grid, rotations, exact parts and connection rules remain unresolved. Technical success does not establish generic-catalogue user value.

### T11 — Connect one inspection path per studio

> Prototype evidence (2026-12-02): Static sample illustrations show distinct Paper, Book, and Brick workspace treatments. Playwright captures exist for desktop Paper/Book and tablet/small-screen Brick. The views are not connected to backend results, do not implement studio inspection, and do not satisfy T11 acceptance criteria; T11 remains pending.

- **Description:** Render sample results from each prototype in the React shell. Keep camera, selection, and transient control state local; fetch authoritative design results from the backend.
- **Dependencies:** T05, T08–T10.
- **Estimate:** 2 hours.
- **Priority:** P1.
- **Acceptance criteria:** Paper and Brick expose their 3D inspection surface where available; Paper net and Book layout have a 2D/structured view; each workspace has an equivalent non-drag action for the prototype operation shown; no mock result is labeled calculated.
- **Files/modules:** `frontend/src/studios/{paper,book,brick}`, `frontend/src/components`; small UI tests.
- **Required tests:** Frontend unit tests for server-result rendering and keyboard/menu operation; manual desktop and tablet viewport inspection.
- **Technical risks:** Two hours can produce a proof surface only. It cannot satisfy full responsive editor or accessibility acceptance.

### T12 — Probe export packaging and resource bounds

- **Description:** Prioritize complete Paper output and then Book sample files from the prototypes. For Paper/Book SVG, test the owner-approved ZIP naming and manifest and verify one SVG per sheet. Measure basic generation time and memory; mark all numeric limits as candidates only.
- **Dependencies:** T08–T10.
- **Estimate:** 3 hours.
- **Priority:** P0 for V1 export feasibility.
- **Acceptance criteria:** Each produced file includes every represented page/sheet/placement required by its fixture; Paper/Book archive contains one deterministic SVG per sheet plus manifest; Paper physical dimensions and print scale are checked alongside artifact dimensions; induced failure does not produce a claimed successful partial file; measurements record hardware/runtime, duration, and bytes.
- **Files/modules:** `backend/src/main/java/.../platform/export`, studio export adapters, test artifact fixtures.
- **Required tests:** JUnit file-content/manifest and deterministic-name checks; manual PDF print-scale spot check; forced error/temp-cleanup check where spooling exists.
- **Technical risks:** This is a sample feasibility probe, not the maximum-workload F-05 gate. Synchronous export remains conditional on early memory/response-time evidence.

### T13 — Integrate, verify and record the evidence

- **Description:** Run focused integration and regression checks across all changed prototype paths, connect the thin client to the backend, manually inspect one desktop flow per studio and the generated files, fix cross-boundary defects, and publish a pass/fail record for each prototype. This is bounded prototype regression, not full V1 regression. Do not label partial checks as V1 acceptance.
- **Dependencies:** T03–T12.
- **Estimate:** 6 hours.
- **Priority:** P0.
- **Acceptance criteria:** Clean build and local Compose path work; focused integration/regression outcomes and manual observations are recorded for Paper, Book, and Brick; studio-specific algorithms remain independent; blockers and remaining tasks are linked; no account, export, migration, or UI claim lacks evidence.
- **Files/modules:** frontend/backend test trees, Compose/build config, `docs/FEASIBILITY_PLAN.md`, `docs/TEST_STRATEGY.md`, `docs/RELEASE_CRITERIA.md`.
- **Required tests:** Backend JUnit, frontend unit tests, PostgreSQL integration checks, cross-studio prototype regression, artifact inspection, manual desktop and tablet viewport/keyboard observations, and a small Playwright smoke only if a working browser route exists. The six-hour task does not claim exhaustive regression or release verification.
- **Technical risks:** Integration failures consume the reserve. Browser smoke does not constitute live verification of full product workflows.

### T14 — Handoff and revised estimate

- **Description:** Verify the local Docker image/Compose path, document how a future hosted release would require a separately selected provider, and record the prototype findings, unresolved decisions, updated full-V1 hours, and release recommendation for owner review.
- **Dependencies:** T01–T13.
- **Estimate:** 3 hours.
- **Priority:** P0.
- **Acceptance criteria:** The local image and Compose path start from a clean checkout; production host/proxy/secrets/mail/backup choices remain explicitly open; every feasibility question has evidence or remains open; failed gates are not disguised; no implementation commitment or completion claim is made; the owner can decide whether to replan after user-validation prerequisites.
- **Files/modules:** Docker build and Compose configuration; `docs/IMPLEMENTATION_PLAN.md`, `docs/TASK_BREAKDOWN.md`, `docs/TEST_STRATEGY.md`, `docs/RELEASE_CRITERIA.md`, `docs/FEASIBILITY_PLAN.md`.
- **Required tests:** Clean local image build/startup, health/readiness and migration ordering smoke; independent document/traceability review and owner review.
- **Technical risks:** Prototype estimates may be invalidated by physical testing or user evidence; preserve uncertainty in the revised plan.

## Capacity-dependent extension tasks

Run these only if actual availability exceeds the 65-hour baseline. Deferring them leaves evidence incomplete; it does not remove approved V1 requirements.

### T15 — Extend Paper cases and physical print checks

- **Description:** Deepen the Paper prototype to cover additional valid cases and physical print evidence beyond the baseline smoke fixtures.
- **Dependencies:** T08, T12.
- **Estimate:** 8 hours.
- **Priority:** P0 gate extension.
- **Acceptance criteria:** Add a second valid case per approved family where feasible; print physical check pages; record scale against the proposed ±1% screening criterion and assembly findings. The full F-01 user study remains separate.
- **Files/modules:** Paper domain tests and feasibility artifacts.
- **Required tests:** Additional deterministic, topology, dimension, print and physical assembly checks.
- **Technical risks:** Failure in any family blocks the Paper technical gate; do not drop the family.

### T16 — Expand Book reference matrix

- **Description:** Add page-count/signature boundary cases and independent checks for both binding profiles.
- **Dependencies:** T09, T12.
- **Estimate:** 4 hours.
- **Priority:** P0 gate extension.
- **Acceptance criteria:** Exercise supported page-count/signature boundaries for both binding types against independent references and record unresolved binding assumptions.
- **Files/modules:** Book domain tests and feasibility artifacts.
- **Required tests:** Page permutation, blank-page, signature, staple/hole, material, and physical scale checks.
- **Technical risks:** Owner inputs may be needed before a valid matrix can be completed.

### T17 — Extend Brick examples and user-mapping preparation

- **Description:** Add the approved three example structures and prepare a participant exercise for matching generic catalogue parts to real components.
- **Dependencies:** T10.
- **Estimate:** 4 hours.
- **Priority:** P0 gate extension.
- **Acceptance criteria:** Represent the house and two other approved demonstration structures using the candidate catalogue; produce a participant task sheet that compares generic items with real components. This prepares but does not pass the separate user-validation gate.
- **Files/modules:** Brick catalogue/example fixtures; `docs/DIFFERENTIATION_HYPOTHESES.md` only for evidence capture if the owner approves updates.
- **Required tests:** Fixture validity, count reconciliation, stage mapping, and review of the participant task protocol.
- **Technical risks:** No user validation result can be inferred from internal examples.

### T18 — Add browser smoke and accessibility checks

- **Description:** Add a small Playwright path for the available prototype UI and inspect its keyboard and tablet interaction.
- **Dependencies:** T05, T11, T13.
- **Estimate:** 4 hours.
- **Priority:** P1.
- **Acceptance criteria:** A Playwright smoke verifies the available packaged route and one prototype path per studio where possible; manual review covers keyboard focus and a tablet viewport. Record unavailable flows as gaps.
- **Files/modules:** Playwright configuration and `frontend/e2e`; `docs/TEST_STRATEGY.md`.
- **Required tests:** Playwright smoke, keyboard-only walkthrough, viewport check, and download inspection if a real export path is available.
- **Technical risks:** A prototype smoke does not replace the full target-release Playwright matrix or screen-reader evaluation.

## Effort summary

| Work | Hours |
|---|---:|
| Baseline tasks T01–T14 | 55 |
| Baseline contingency | 10 |
| Baseline ceiling | 65 |
| Optional extensions T15–T18 | 20 |
| Additional contingency beyond baseline reserve | 0 |
| Maximum ceiling | 85 |

Task estimates are planning estimates, not booked time or completed work. Any scope or estimate change must preserve the approved three-studio acceptance criteria unless the owner explicitly approves revised product documents.
