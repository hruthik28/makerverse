# Milestone 6.43 — PostgreSQL Runtime Verification and Gate Evidence

Date: 2026-12-04  
Overall status: **BLOCKED for PostgreSQL/API/browser runtime verification; Phase 7 NOT READY and unauthorized.**

## Scope and state inspected

Re-read `AGENTS.md`, Milestones 6.41 and 6.42, the authoritative readiness plan, final Phase 7 assessment, project status, `OWNER_DECISIONS.md`, the delegated decision record, API/data/security contracts, migration source, test strategy, release criteria, Compose, role bootstrap, Playwright lifecycle, feasibility readiness, and feasibility runsheets. Inspected the current uncommitted checkout and test files; findings below supersede earlier environment assumptions where they differ.

The current source contains V1/V2 migrations, the guarded PostgreSQL integration test, `ops/postgres/init-roles.sh`, loopback Compose bindings, generic exception responses, exception-redaction test, and a unique-project E2E lifecycle runner. It does not contain authentication/session handlers, project/revision persistence APIs, cursor/recovery endpoints, or studio workflows. Thus their integration acceptance criteria cannot currently be exercised by a live API even if a database is brought up.

## Isolated PostgreSQL recovery

### Safe routes checked

1. **Docker Desktop:** Docker CLI 25.0.2 and Compose 2.24.3 exist. Docker Desktop executable exists under `C:\Program Files\Docker\Docker`, but no Docker Desktop/backend process was running at inspection time. `docker context ls` listed `default` at `npipe:////./pipe/docker_engine` and `desktop-linux` at `npipe:////./pipe/dockerDesktopLinuxEngine`; `docker info` failed because the default pipe does not exist, and the E2E runner confirmed both contexts unavailable.
2. **Windows service:** Service Control Manager enumeration returned access denied. One elevated `Start-Service -Name com.docker.service` attempt was made in Milestone 6.42 and failed with “Cannot open service.” No further privileged attempt was made in this milestone.
3. **WSL:** `wsl --list --verbose` returned `Wsl/E_ACCESSDENIED`; no distribution inventory could be read. No WSL service/database action was attempted.
4. **Local PostgreSQL:** `where.exe psql`, `postgres`, `pg_ctl`, and `initdb` found no binaries. `Get-Command` and Program Files inspection found no PostgreSQL installation/service. `winget` exists but package managers (`choco`, `scoop`) and approved PostgreSQL runtime were not available. No installation was attempted because WSL/service elevation is restricted and adding a new host DB runtime would be a broader host change than this sandbox can safely perform.

No test runtime, database, Docker container, or volume was created. No existing data was read, migrated, or modified. No H2, SQLite, mock, or in-memory substitution was made. A real PostgreSQL connection and health check therefore **did not succeed**.

**Single required user action to unblock this path:** open **Docker Desktop** from the Windows Start menu and wait until its status reports the engine is running. This starts the already-installed local engine; do not choose Reset, Factory Reset, Clean/Purge data, or prune. Then the isolated runner can be rerun. If Windows denies normal startup, stop there and arrange host administrator support; do not retry elevation from this task.

### Runtime checks

| Check | Status | Evidence |
|---|---|---|
| PostgreSQL instance/version/connection/health | BLOCKED | No daemon, service, local binaries, or accessible WSL inventory. No PostgreSQL version could be queried. |
| Empty-database Flyway migration | NOT RUN | Requires isolated PostgreSQL. |
| V2 verification-state constraint | DOCUMENTED + COMPILED; DB NOT VERIFIED | V2 migration exists; guarded regression assertions compiled. |
| Effective PUBLIC/app/migrator grants | DOCUMENTED + COMPILED; DB NOT VERIFIED | Bootstrap revokes/grants and integration assertions exist; no runtime role query was possible. |
| Existing-schema/data upgrade | NOT RUN | No safe disposable database copy was available. V2 fails closed if legacy rows violate the constraint; no automatic data correction is performed. |
| Backend API integration/auth/owner isolation | NOT RUN / partly NOT IMPLEMENTED | PostgreSQL unavailable; application has no auth/project/cursor/recovery APIs to exercise. |
| Playwright | BLOCKED before browser launch | Runner command failed at Docker preflight; browser tests did not execute. |
| Responsive/accessibility | NOT RUN | No supported live application session or accessibility test execution occurred. |

## Verification actually executed

| Command | Result |
|---|---|
| `mvn -B verify` in `backend` (elevated execution after the sandboxed Java-agent launch stalled/access-denied) | **BUILD SUCCESS**; 9 discovered, 8 passed, 1 skipped. The skipped test was `CoreSchemaPostgresIntegrationTest`, gated on `MAKERVERSE_TEST_DATABASE_URL`. The new SQL/privilege assertions compile but did not execute. |
| `npm run test:unit` in `frontend` | **PASS**, 3/3. |
| `npm run build` in `frontend` | **PASS**. This is not UI/runtime acceptance. |
| `npm run test:e2e` in `frontend` | **BLOCKED**, “Docker daemon is unavailable on the current and desktop-linux contexts.” Playwright was not invoked. |
| `docker --context desktop-linux compose -f compose.yaml config --quiet` | **PASS** for Compose syntax/interpolation only; no services were started. |
| PowerShell parser on `frontend/scripts/test-e2e.ps1` | **PASS**. |

The E2E runner is configured to use a unique Compose project/volume and random process-local secrets, wait for the backend health endpoint, run backend tests and repeated migration, launch the browser suite, and clean only resources owned by its project. It uses `reuseExistingServer: false`. This lifecycle is statically reviewed and syntax-checked, but has not run end-to-end. The existing browser tab at `localhost:5173` is not evidence of a working PostgreSQL-backed API and was not treated as one.

## Independent review of Milestone 6.42 corrections

A separate read-only reviewer (`/root/independent_security_static`, explorer role) was assigned after the fixes were made. The reviewer did not author the fixes. Because Git has no commits, authorship independence cannot be authenticated through repository history. The review was source-level only, not a penetration test or runtime test.

The reviewer confirmed statically:

- V2 requires pending users to have null `email_verified_at` and non-null expiry, and active users to have non-null verification time and null expiry.
- Integration assertions cover V1/V2 history, denial of runtime database CREATE/TEMP and schema CREATE, schema USAGE, valid pending/active rows, and three invalid combinations with rollback.
- Role bootstrap explicitly revokes PUBLIC database/schema rights, grants CONNECT to app/migrator, USAGE to app, CREATE only to migrator, and scoped default table/sequence privileges.
- Compose application/frontend ports remain loopback-only; API errors remain generic; logging excludes exception message/throwable while retaining trace ID and exception class.
- No new static issue was found in these specific corrections.

The reviewer reiterated that V2 will fail if existing `app_user` rows violate its invariant, so a preflight and explicit recovery plan are required before upgrading any existing populated database. No migration, effective privilege query, authorization/owner isolation path, cursor/recovery endpoint, or penetration testing was executed. OR-08 remains open.

## Fingerprint provenance

Current hashes were recomputed with PowerShell `Get-FileHash -Algorithm SHA256`:

| File | Current SHA-256 | Recorded comparison |
|---|---|---|
| `docs/CONFIGURATION_FINGERPRINT_VECTORS.json` | `52BE1DABAF3D168384017341C74AB2E137AC34F8286E70788623B98E0E4B7565` | Matches the later 6.34/6.37/6.38 baseline. Milestone 6.33 recorded `52BE1DABAF3D168384017341C74AB2E137AC34F8286E70723B98E0E4B7565`. |
| `docs/CONFIGURATION_FINGERPRINT_INPUT_VECTORS.json` | `27BCB85FA5EE4678E92951DF44B3E74BE150DECEA47DA502CCE18EAEB1997775` | Matches the cited historical/current baselines. |

The precise older value is also repeated by the Milestone 6.33 independent report and its later traceability audit; the 6.34 correction record already states the later vector digest. Both fixture JSON files are present only once in the current repository, and the repository has no Git history or alternate fixture backup. Therefore the available evidence cannot distinguish a prior fixture revision from a repeated report/baseline transcription error. The discrepancy remains **unresolved historical provenance**; current fixture integrity matches the later baseline. No fixture was edited. Hashes do not prove canonicalizer correctness or fixture behavior.

## Evidence protocols prepared and remaining external work

The detailed Paper, Book, and Brick experiment protocols already exist in [STUDIO_FEASIBILITY_READINESS.md](STUDIO_FEASIBILITY_READINESS.md) and [FEASIBILITY_EVIDENCE_RUNSHEETS.md](FEASIBILITY_EVIDENCE_RUNSHEETS.md); they identify inputs, physical procedures, measurements, thresholds, artifacts, failures, and sign-off. I added practical [participant session](FEASIBILITY_EVIDENCE_RUNSHEETS.md#participant-session-record-template) and [visual-reference decision](FEASIBILITY_EVIDENCE_RUNSHEETS.md#owner-visual-reference-review) templates. They are blank protocols, not evidence or approval.

- Paper requires independently checked geometry/adjacency references, measured 100% print outputs and physical assembly of all four families, followed by its separate participant study.
- Book requires independently calculated imposition for both binding methods, printed scale/marks and physical builds for each, followed by the binding participant study.
- Brick requires a versioned generic catalogue, three representative designs, independent quantities/stages, outputs and real component/bin mapping, followed by its qualified audience study.
- Shared cross-studio validation requires screened multi-craft participants, observed repeat workflows and documented product-vs-specialist comparisons.
- Visual-reference approval requires the owner to review a concrete versioned screen/reference package and explicitly approve, request changes, or defer. No package review/decision is recorded here.
- Exact release tuples and production admission limits still require measured workloads and owner review. No physical equipment, participants, owner visual decision, or deployment target evidence was available in this milestone.

## Decision and release gate status

Current owner records remain: OR-01–OR-05 resolved under the 2026-12-04 delegation; OR-06 Conditional; OR-07 Pending evidence; OR-08 Pending required independent review; OR-09 Not authorized. No state was changed here.

| Gate | Status | Evidence needed next |
|---|---|---|
| Documentation / traceability | PARTIAL | Resolve historical digest provenance only if original source evidence becomes available; maintain all prior audit records. |
| Delegated decisions | PARTIAL | OR-01–05 documented; OR-06 isolated legacy preflight; OR-07 physical/workload evidence; OR-08 independent contract review; OR-09 separate authorization. |
| PostgreSQL/migrations | BLOCKED | User starts existing Docker Desktop normally or supplies isolated PG17; then run fresh migration, V2 checks, effective grants, and existing-data copy upgrade. |
| API/Playwright | BLOCKED / NOT IMPLEMENTED | Real DB-backed API capabilities are absent; complete backend implementation only after their feasibility, contract, and authorization gates. Prototype Playwright requires Docker for configured lifecycle. |
| Independent security | PARTIAL | Static post-fix review completed with no new source issue in reviewed corrections; runtime PostgreSQL, auth/ownership APIs, and penetration checks remain unavailable. |
| Paper / Book / Brick feasibility | NOT RUN | Execute evidence protocols with equipment and retain raw artifacts, with strict Paper → Book → Brick order. |
| Participant validation | NOT RUN | Recruit qualified users and execute defined tasks with consented evidence. |
| Visual-reference approval | NOT OBTAINED | Owner reviews concrete versioned design package and records explicit disposition. |
| Release | NOT READY | All implementation, database, security, feasibility, participant, visual, accessibility, operations, and release criteria remain evidence gates. |
| Phase 7 / OR-09 | NOT AUTHORIZED | Do not begin. |

## Files changed in Milestone 6.43

- `docs/FEASIBILITY_EVIDENCE_RUNSHEETS.md` — added participant-session and owner visual-reference record templates.
- `docs/SECURITY_DESIGN.md` — recorded post-fix static review scope and limitations.
- `docs/TEST_STRATEGY.md` — recorded actual current outcomes and skipped checks.
- `docs/RELEASE_CRITERIA.md` — clarified that skipped/blocked runtime checks do not satisfy release gates.
- `docs/PROJECT_STATUS.md`
- `docs/AUTHORITATIVE_READINESS_EXECUTION_PLAN.md`
- `docs/FINAL_PHASE_7_READINESS_ASSESSMENT.md`
- `docs/MILESTONE_6_43_POSTGRESQL_RUNTIME_VERIFICATION_AND_GATE_EVIDENCE.md` — this report.

No implementation, migration, fixture JSON, Docker configuration, database, volume, or historical audit file changed in this milestone. Nothing was staged or committed; no remote was created. The repository has no `HEAD` commit and Git reports the checkout contents as untracked, so commit/branch provenance cannot be authenticated.

## Ranked blockers and precise next steps

1. **User action:** open Docker Desktop from Start and wait for “Engine running”; do not reset or prune. If startup is denied, arrange host administrator assistance to start the installed service. This is the only action currently needed to make the configured isolated Compose PostgreSQL route available.
2. **After engine health:** run the unique-project E2E lifecycle; capture PG version/health; verify empty DB migrations, V2 constraints and grants; execute Maven integration; create a disposable V1/representative-data DB copy and test upgrade; then run API and Playwright checks. Preserve migration logs and test artifacts.
3. **If no Docker:** host administrator or environment owner must provide an already installed isolated PostgreSQL 17 service; do not install a package or start a privileged WSL distro from this restricted process.
4. **External evidence:** schedule Paper, then Book, then Brick physical/workload runs; recruit participant cohorts; obtain the owner’s visual-reference decision; complete independent semantic contract review and any remaining security review. Keep each evidence source and threshold distinct.
5. **Phase 7:** remains NOT READY and unauthorized until every mandatory gate has verifiable evidence and OR-09 is explicitly authorized.
