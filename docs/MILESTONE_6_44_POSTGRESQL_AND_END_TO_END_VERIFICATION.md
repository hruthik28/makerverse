# Milestone 6.44 — PostgreSQL and End-to-End Verification

**Date:** 2026-12-05  
**Result:** **BLOCKED — no Docker server or local PostgreSQL was available. Phase 7 remains NOT READY and unauthorized.**

## Current checkout and source of truth

Inspected `AGENTS.md`, Milestones 6.41–6.43, current readiness records, owner decision register/delegated record, API/data/security/test/release docs, Compose, role bootstrap, migrations, integration test, E2E runner and browser tests. Current source has only `GET /api/v1/health` as a controller route. There are no authentication/session endpoints, owner-scoped project/revision APIs, cursor/recovery APIs, or studio workflow APIs. Therefore those acceptance behaviors are not executable in this checkout; this milestone does not invent or mock them.

Paper → Book → Brick, full approved V1 scope, and the 28-day / 65–85-hour baseline remain unchanged. OR-01–OR-05 retain their delegated 2026-12-04 dispositions; OR-06 conditional, OR-07 pending evidence, OR-08 pending required review, OR-09 not authorized. No state changed.

## Docker / PostgreSQL availability

Non-destructive commands run:

```text
docker version
docker compose version
docker --context desktop-linux version
docker --context desktop-linux compose version
docker ps -a
docker volume ls
docker compose ls --all
docker --context desktop-linux ps -a
docker --context desktop-linux volume ls
docker --context desktop-linux compose ls --all
wsl --list --verbose
where.exe psql
where.exe postgres
where.exe pg_ctl
where.exe initdb
```

Docker client is **25.0.2** (API 1.44, windows/amd64); Compose is **v2.24.3-desktop.1**. The default server endpoint `//./pipe/docker_engine` and the `desktop-linux` endpoint `//./pipe/dockerDesktopLinuxEngine` both fail with “The system cannot find the file specified.” Every container/volume/Compose-list query failed at the same missing engine endpoint, so existing container/volume state is **unknown**, not empty. No data operation was attempted.

`docker --context desktop-linux compose -f compose.yaml config --quiet` without temporary values stops on the required-but-unset `MAKERVERSE_DATABASE_PASSWORD`. Repeating configuration parsing with temporary dummy process-only values succeeded. No service was started and all prior process environment values were restored. This establishes Compose syntax/interpolation only, not engine connectivity or service-start safety.

WSL enumeration returned `Wsl/E_ACCESSDENIED`. `where.exe` found no PostgreSQL client/server/control binaries. Program Files inspection found no PostgreSQL installation. No alternate local PostgreSQL runtime was available. The Compose file pins PostgreSQL 17.12 by image digest, but a real PostgreSQL server/version could not be queried and PostgreSQL health was not established. Windows denied service-manager inspection in 6.43; the prior single elevated service-start attempt was denied. No further privileged attempt was made.

**Single user/admin action required:** open the existing Docker Desktop app from Start and wait for the engine status to show **Engine running**. This starts the installed local engine. Do not select reset/factory reset/clean/purge/prune. If ordinary startup is denied, host administration must start the existing service. After startup, re-run the read-only engine/version/container/volume inventory before composing anything. Then use only the runner's uniquely named project and test volume.

## Database and API verification

| Requirement | Status | Explanation |
|---|---|---|
| Fresh isolated PostgreSQL database and health check | BLOCKED | Engine absent; no real database connection/version. |
| Empty database Flyway migration V1 and V2 | NOT RUN | Requires PostgreSQL. |
| V1-to-V2 supported upgrade / existing-data preservation | NOT RUN | No disposable prior-schema data copy could be created. V2 fails closed if existing account rows violate the new invariant; no automatic data repair. |
| Schema, indexes, foreign keys, constraints | DOCUMENTED / NOT RUNTIME VERIFIED | Migration source is inspectable; no catalog query or migration execution. |
| Registration/verification consistency assertions | COMPILED / SKIPPED | `CoreSchemaPostgresIntegrationTest` checks valid pending/active rows and rejects three invalid combinations; the class is guarded by `MAKERVERSE_TEST_DATABASE_URL` and did not execute. |
| PUBLIC and runtime-role privilege assertions | COMPILED / SKIPPED | Bootstrap explicitly revokes PUBLIC database/schema privileges and grants scoped rights; effective PostgreSQL ACLs were not queried. |
| Existing-data compatibility | NOT RUN | No real test copy available. |
| Backend/API/authentication/owner isolation/recovery/cursor | NOT IMPLEMENTED / NOT RUN | Only health endpoint exists; no fake persistence/security substitute used. |

## Backend, frontend, and browser results

| Command | Result |
|---|---|
| `mvn -B verify` (latest actual run recorded in Milestone 6.43) | **BUILD SUCCESS**, 9 discovered, 8 passed, 1 skipped (`CoreSchemaPostgresIntegrationTest`: no database URL). No new Java/SQL implementation change occurred after that run; this milestone's work was documentation only. |
| `npm run test:unit` (rerun 2026-12-05) | **PASS**, 3/3. |
| `npm run build` (rerun 2026-12-05) | **PASS**. Prototype build only. |
| `npm run test:e2e` (rerun 2026-12-05) | **BLOCKED** before Playwright: “Docker daemon is unavailable on the current and desktop-linux contexts.” |
| `docker --context desktop-linux compose -f compose.yaml config --quiet` | Initial parse stopped because required `MAKERVERSE_DATABASE_PASSWORD` was unset. Repeated with temporary dummy process-only values: **PASS** configuration parsing only; variables restored and no service started. |
| Responsive / keyboard / contrast browser cases | NOT RUN | Existing `prototype.spec.ts` contains tablet/small-screen and keyboard/contrast checks, but Playwright did not start. No manual visual/accessibility approval. |
| Compose services / backend health / migrations | NOT RUN | No services started. Compose syntax success from prior milestone is not service health evidence. |

The Playwright suite has six prototype tests, including the real backend health-proxy check. It was not run. Browser content already open at localhost is not treated as evidence that this checkout's backend and PostgreSQL are healthy. The runner is configured for unique project/volume, readiness polling, migrations, backend tests, browser run and scoped cleanup; it was not exercised past daemon preflight. No test was marked passed based on a skip or blocked run.

## Security review and fingerprint provenance

The separate read-only post-fix reviewer rechecked V2, its regression assertions, PUBLIC revokes/scoped grants, loopback bindings and exception redaction and found no new static issue in those changes. This was a separate static source review; Git history has no commits, so authorship cannot be authenticated. It is not a penetration test, live privilege check, runtime authorization review, or proof that OR-08's full detailed review is complete. OR-08 remains pending.

No new provenance source was found for the Milestone 6.33 fingerprint hash discrepancy. Current hashes were recalculated with PowerShell `Get-FileHash -Algorithm SHA256`:

- `docs/CONFIGURATION_FINGERPRINT_VECTORS.json`: `52BE1DABAF3D168384017341C74AB2E137AC34F8286E70788623B98E0E4B7565` (matches later baseline; differs from 6.33 report's `...6E70723B...`).
- `docs/CONFIGURATION_FINGERPRINT_INPUT_VECTORS.json`: `27BCB85FA5EE4678E92951DF44B3E74BE150DECEA47DA502CCE18EAEB1997775` (matches recorded value).

Fixtures were not modified. With no Git history or alternate copy, the old value's origin remains unresolved; do not infer a historical fixture version or report typo.

## Feasibility and review gates

The exact F-01 Paper, F-02 Book, F-03 Brick and H7/F-05 protocols already exist in the feasibility readiness and evidence runsheets; Milestone 6.43 added participant-session and owner visual-review forms. No protocol constitutes evidence.

- **Paper first:** four approved families; independent geometry/adjacency references; repeated net/instruction derivation; PDF/SVG ZIP checks; 100% print measurement and physical assembly; then separate 8-maker study. Record configurations, exact versions, outputs/manifests, ruler/caliper measurements, photos/build notes, deviations and reviewer signoff.
- **Book second:** both saddle-stitch and pamphlet-stitch; independently checked page/signature matrices across supported counts; marks/materials/blank cases; print measurement and at least one physical build per binding; then separate 8-participant study. Retain matrices, PDFs/ZIPs, measurements, build photos and failures.
- **Brick third:** frozen test catalogue/release; house plus two other designs; rotations/connections/collision/inventory/stage checks; independent counts, PDF/CSV and actual generic-part/bin mapping; then qualified audience study. Retain catalogue, placements, BOM/stage oracles, artifacts, mapping observations and failures.
- **H7/F-05:** measured candidate bounds for workload, concurrency, failure, restart and cleanup; record request/decode sizes, counts, latency, RSS, artifacts/spool and side effects. Candidates are not approved production limits without evidence/review.
- **Participants:** recruit the documented target audiences; use participant codes, informed consent, scripted tasks/comparators, completion/time/errors/help/rework, artifacts and predeclared thresholds. No participants were available here.
- **Visual reference:** owner must review an exact versioned screen/reference package and explicitly approve, request changes, or defer; no decision/evidence exists.
- **Independent review:** complete semantic OD-R3/OD-R4 review with transparent reviewer provenance. Current static security review addresses only the 6.42 code corrections.

## Gate assessment

| Gate | Current status |
|---|---|
| Documentation and decision records | PARTIAL; OR-01–05 delegated choices recorded; historical hash provenance unresolved. |
| Implementation/API completeness | NOT READY; required authentication, persistence, recovery/cursor and studio APIs absent. |
| PostgreSQL/migration/runtime | BLOCKED; no engine/server, integration test skipped. |
| Browser/API integration | BLOCKED / NOT RUN; Playwright did not launch and API routes are absent. |
| Static security | PARTIAL; post-fix source review completed with Git-authorship limitation. |
| Runtime security / penetration test | NOT RUN. |
| Paper / Book / Brick | NOT RUN; physical and workload evidence outstanding. |
| Participant validation | NOT RUN. |
| Owner visual reference | NOT OBTAINED. |
| Release | NOT READY. |
| OR-06 / OR-07 / OR-08 / OR-09 | Conditional / pending evidence / pending review / not authorized. |
| Phase 7 | **NOT READY — NOT AUTHORIZED.** |

## Files changed in Milestone 6.44

- `docs/MILESTONE_6_44_POSTGRESQL_AND_END_TO_END_VERIFICATION.md` (new)
- `docs/PHASE_7_ELIGIBILITY_READINESS_ASSESSMENT.md` (new)
- `docs/PROJECT_STATUS.md`
- `docs/AUTHORITATIVE_READINESS_EXECUTION_PLAN.md`
- `docs/FINAL_PHASE_7_READINESS_ASSESSMENT.md`
- `docs/TEST_STRATEGY.md`
- `docs/RELEASE_CRITERIA.md`
- `docs/SECURITY_DESIGN.md`

No source, migration, fixture, infrastructure, database, Docker volume, or historical audit document changed in this milestone. No file was staged or committed; no remote was created. The repository has no Git `HEAD` commit, and all contents remain untracked in the observed Git status.

## Ranked remaining blockers

1. **User action:** start the installed Docker Desktop normally from Start and wait for Engine running; if Windows denies it, host admin starts the existing service. Do not reset/prune.
2. **Infrastructure evidence after startup:** inventory current containers/volumes, run isolated PG17 health, fresh migration, V1-to-V2 upgrade on disposable data, privilege checks, PostgreSQL integration and backend/browser checks. This milestone did not verify any of those runtime outcomes.
3. **Repository implementation gates:** authentication, owner persistence APIs, recovery/cursor and studio workflows remain absent and gated; do not implement before required contract/feasibility/authorization gates.
4. **External evidence:** Paper → Book → Brick physical/workload experiments; participant studies; owner visual-reference decision; independent contract review; deployment/release evidence.
5. **Authorization:** OR-09 remains Not authorized. Do not begin Phase 7 / Milestone 7.

## Follow-up verification recheck — 2026-12-05

After the original Milestone 6.44 snapshot, the Docker check was repeated: client 25.0.2 and Compose v2.24.3 were available, but `docker version` and `docker info` still could not connect because `//./pipe/docker_engine` was absent. No containers, volumes, or Compose projects could be inventoried; their state remains unknown. No service operation was retried.

Current independent local commands:

| Command | Result |
|---|---|
| `npm run test:unit` | PASS, 3/3. |
| `npm run build` | PASS. |
| `npm run test:e2e` | BLOCKED before Playwright: Docker daemon preflight failed. |
| `mvn -B verify` (outside the sandbox after the sandboxed invocation encountered process/pipe restrictions) | PASS: 9 tests, 8 passed, 0 failed, 1 skipped. The skipped case is the guarded PostgreSQL integration test; no database URL/server was available. |
| `mvn -B -DforkCount=0 verify` | NOT COMPLETED: reached `ApiExceptionHandlerTest`, then Java dynamic-attach pipe access failed and the run stalled; stopped without a test summary. |
| `mvn -B -DforkCount=0 -Dtest=RequestValidationApiTest test` | PASS, 3 tests, 0 failures/errors/skips. Targeted unit/API validation only. |

The successful full Maven run is current executable evidence for the non-database suite; it does not verify PostgreSQL, migrations, backend integration, or browser integration. Current fixture hashes were recomputed and still match the recorded current baselines: fingerprint vectors `52BE1DABAF3D168384017341C74AB2E137AC34F8286E70788623B98E0E4B7565`, input vectors `27BCB85FA5EE4678E92951DF44B3E74BE150DECEA47DA502CCE18EAEB1997775`. The old Milestone 6.33 discrepancy remains unresolved. No source, migration, fixture, Docker data, decision state, stage, commit, or remote was changed by this recheck.

## Post-follow-up implementation safety review — 2026-12-05

The current worktree was re-inspected. Docker client 25.0.2 and Compose v2.24.3 are available; `docker version`, `docker ps --all`, `docker volume ls`, and `docker compose ls` fail because `//./pipe/docker_engine` is absent. No container or volume inventory is available, and no engine/service operation was attempted. Compose configuration parses with temporary process-only validation values; no project service started.

The E2E safety helper suite passed. A fresh `npm run test:e2e` passed its safety checks and then exited 1 at the guarded Docker preflight; Playwright did not launch. `npm run test:unit` passed 3/3 and `npm run build` passed. A fresh sandboxed Maven run was interrupted after Windows denied a Java process/pipe operation; its output had no test summary, so it is NOT a result. The last complete standard Maven result remains the earlier 9 discovered / 8 passed / 0 failed / 1 skipped PostgreSQL case, as recorded above; the PostgreSQL test still has not run.

Source-level corrections added after the earlier static review: role reconciliation is transactional and preserves existing passwords; database health probes TCP before downstream reconciliation; migration history is separately checked as successful V1–V3 using migrator credentials; E2E refuses unknown Docker contexts and fails if it cannot verify safe volume cleanup; frontend Docker build context allows only currently imported files. A separate reviewer statically rechecked these changes and reported no remaining issue in this scope. Reviewer identity is separate within the collaboration session, but no Git commits exist to authenticate authorship; this is not independent runtime validation. No actual volume cleanup, role ACL, migration, image-context, backend, API, browser, or security runtime behavior was verified.

No protected fixture changed. Current SHA-256 values remain fingerprint vectors `52BE1DABAF3D168384017341C74AB2E137AC34F8286E70788623B98E0E4B7565` and input vectors `27BCB85FA5EE4678E92951DF44B3E74BE150DECEA47DA502CCE18EAEB1997775`. OR-01–OR-05 remain as delegated in the authoritative record; OR-06 conditional, OR-07 pending evidence, OR-08 pending required review, OR-09 not authorized. No owner decision was changed.

The paragraph above's interrupted sandboxed Maven attempt was superseded by a fresh standard run outside the sandbox: `mvn -B verify` completed with **9 tests, 8 passed, 0 failed, 1 skipped** (`CoreSchemaPostgresIntegrationTest`, guarded because PostgreSQL was unavailable). The E2E runner was also rerun after the source fixes: safety assertions passed, then the local Docker preflight failed with “No supported local Docker Desktop engine is available”; Playwright remained NOT RUN. Both current fingerprint hashes were independently recomputed with `Get-FileHash -Algorithm SHA256` and match the recorded current baseline. The earlier 6.33 hash remains unresolved.

## Additional repository-resolvable fixes — 2026-12-05

A second separate read-only reviewer identified four further source/test issues. Password values had been placed in `psql -v` process arguments; both role scripts now leave values in environment variables and the SQL script imports them with psql `\getenv`, retaining SQL-literal quoting through `:'variable'`. The backend Docker context previously allowed arbitrary files below `src`; `backend/.dockerignore` now allowlists the exact current production sources, configuration, migrations and tests. `ApiExceptionHandler` now parses Spring bracket indices into separate RFC 6901 pointer tokens and retains `~0`/`~1` escaping; MockMvc coverage checks `/items/0/name`, plus tilde/slash escaping. PostgreSQL constraint assertions now require SQLSTATE `23514`, the expected named V2 constraint for two V2-specific cases, and the V1 `app_user_check` for the overlapping legacy condition; each savepoint rollback is followed by a `SELECT 1` usability check.

A normalized source-path inventory then found that the backend allowlist used the wrong directory for `HealthApiTest.java`; it was corrected to `src/test/java/com/makerverse/platform/api/HealthApiTest.java`. Rechecking found exactly 14 source files and 14 allowlist entries, with no missing or stale paths. A separate reviewer confirmed this normalized mapping and noted that no image build was possible. This structural check does not prove Docker's built context or resulting image contents; Docker remains unavailable.

Post-fix `mvn -B verify` completed successfully: **11 tests, 10 passed, 0 failed, 1 skipped**. The skipped test is the actual PostgreSQL integration test, so SQLSTATE/constraint-identity behavior remains compiled but unexecuted. The two validation pointer tests executed. A separate reviewer rechecked all four findings and confirmed the corrections at source level; the [Surefire RequestValidationApiTest report](../backend/target/surefire-reports/TEST-com.makerverse.platform.api.RequestValidationApiTest.xml) records its five passing test cases. Docker remains unreachable; E2E safety tests pass, but E2E still exits before Playwright. Repository history has no commits, so reviewer/author provenance cannot be authenticated. This is not runtime or penetration evidence.

Additional changed source files in this continuation: `backend/.dockerignore`, `backend/src/main/java/com/makerverse/platform/api/ApiExceptionHandler.java`, `backend/src/test/java/com/makerverse/platform/api/RequestValidationApiTest.java`, `backend/src/test/java/com/makerverse/platform/persistence/CoreSchemaPostgresIntegrationTest.java`, `ops/postgres/init-roles.sh`, `ops/postgres/reconcile-roles.sh`, `ops/postgres/reconcile-roles.sql`; readiness records were updated to reflect current test counts and findings. No fixture changed. No Docker/database service was started or modified. Git remains without reachable `HEAD`, un-staged and without remote.

Files changed in this follow-up include the Compose/role/migration scripts and migration/test sources, frontend E2E runner/safety helper and Docker context rules, plus `DATA_MODEL.md`, `SECURITY_DESIGN.md`, `TEST_STRATEGY.md`, `PROJECT_STATUS.md`, and this report. The repository remains unstaged and uncommitted with no remote. Phase 7 remains **NOT READY — NOT AUTHORIZED**.
