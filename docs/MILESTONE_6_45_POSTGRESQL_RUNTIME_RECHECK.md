# Milestone 6.45 — PostgreSQL Runtime Recheck

**Date:** 2026-12-05  
**Result:** **BLOCKED — Docker Desktop process is running, but its Linux engine is not operational. Phase 7 remains NOT READY and unauthorized.**

## Scope and safety

Continued the repository-resolvable work requested after Milestone 6.44. Re-read `AGENTS.md`, the current eligibility assessment, Milestones 6.43 and 6.44, the readiness plan, project status, owner decisions, test strategy, release criteria, migration scripts, Compose configuration and integration/browser test setup. The repository has no Git `HEAD` or remote; all tracked-looking paths are untracked and the index remains empty. No commit, reset, stage, push, Docker reset, prune or existing-volume deletion was performed.

At the initial successful engine inventory, pre-existing Makerverse and related containers were stopped. Existing volumes included `makerverse_makerverse-db`, `makerverse-r2-existing_makerverse-db`, `makerverse-r2-fresh_makerverse-db`, `makerverse-adopt-fresh_makerverse-db`, and `makerverse-adopt-copy_makerverse-db`; none was targeted by this work.

## Docker and image build

Docker Desktop GUI/backend processes are running. `docker version` returned Desktop 4.27.1, Engine 25.0.2 (Linux amd64), and client 25.0.2; Compose reports v2.24.3-desktop.1. This version response did **not** establish a healthy engine: `docker info`, container/volume listing and Compose operations returned HTTP 500. The current backend log `the local Docker backend log` reports the Docker VM proxy failure `connect tcp 192.168.65.7:2375: no route to host` for container-list requests. Both `default` and `desktop-linux` contexts fail similarly.

`npm run test:e2e` attempted unique Compose project `makerverse-e2e-b845bd8650cb4e9aa8c4ace757001db5`. It passed the runner's endpoint safety checks and stopped at Compose startup with the daemon HTTP 500, before database readiness, image completion or backend health. Docker then could not inspect a possible unique-run volume. The runner withheld volume deletion because ownership could not be established; its attempted best-effort Compose cleanup could not be verified. Any resource from that unique attempt must be inventoried by its exact project label after engine recovery and removed only when ownership is positively confirmed. No pre-existing volume was intentionally changed.

No backend Docker image build or image-content/archive inspection completed in this recheck. The backend `.dockerignore` now has **15** explicit source allowlist entries (the previous 14 plus `PostgresMigrationUpgradeIntegrationTest.java`); a normalized local path check found zero missing files. This proves allowlist/path correspondence only, not Docker build context delivery or image contents.

## PostgreSQL and migration work

No PostgreSQL connection or health check succeeded. Consequently no fresh database was created, no Flyway migration ran, no current-schema or V1 upgrade was executed, and no effective database/schema/table ACL was queried.

Added `backend/src/test/java/com/makerverse/platform/persistence/PostgresMigrationUpgradeIntegrationTest.java`. When explicitly enabled only in the disposable Compose test profile, it creates two named databases within that run's database service: one verifies valid V1 pending/active rows survive V2/V3 migration, and app-role/public privilege assertions; the other verifies V2 rejects an inconsistent legacy active row and preserves the V1 source rows. It drops only those two test databases in its `finally` block. The standard host Maven run compiles this test but skips it because the explicit disposable database environment is absent. Therefore this is prepared regression coverage, not migration evidence.

## Executed verification

| Command/check | Result |
|---|---|
| `docker version` | Version endpoint responded: Desktop 4.27.1, Engine 25.0.2. Does not prove engine health. |
| `docker info`, `docker ps -a`, `docker volume ls`, `docker compose up` | BLOCKED: API HTTP 500; backend log shows no route to Docker Linux VM. |
| `docker compose --profile tests config --quiet` with temporary process-only placeholder values | PASS; Compose syntax/config resolved. No services started by this command. |
| `mvn -B verify` (`backend/`, latest) | BUILD SUCCESS; 13 tests, 11 passed, 0 failed, 2 skipped: `CoreSchemaPostgresIntegrationTest` and `PostgresMigrationUpgradeIntegrationTest`. Both are PostgreSQL-gated. |
| `npm run test:unit` (`frontend/`) | PASS, 3/3. |
| `npm run build` (`frontend/`) | PASS. |
| `powershell -NoProfile -ExecutionPolicy Bypass -File scripts/test-e2e-safety.ps1` | PASS; endpoint allowlist and conservative volume-cleanup decision checks. |
| `npm run test:e2e` (`frontend/`) | BLOCKED before backend health and Playwright by Docker daemon HTTP 500. Playwright: NOT RUN. |
| `docker --context desktop-linux build --progress=plain --tag makerverse-backend-readiness:20261205 ./backend` | BLOCKED, exit 1 before build execution: Docker `_ping` returned HTTP 500. Image contents/archive were not inspected. |
| PostgreSQL API integration tests | NOT RUN; no production auth/project/recovery/cursor API endpoints exist in this repository yet. |

No implementation, database, migration, role privilege, live API, browser, accessibility, or feasibility result is claimed. The healthy health endpoint check did not run.

## Source adjustments in this recheck

- Added the disposable prior-schema upgrade/fail-closed migration test above and included it in the backend Docker source allowlist.
- Added explicit test-profile environment wiring for migration-test credentials. A separate static review then found that fixed database names plus `DROP DATABASE ... WITH (FORCE)` could destroy same-named databases, and the profile enabled the destructive test by default. Corrected it to use UUID-suffixed names, create without pre-drop, record only successful creations, clean each owned DB independently without `FORCE`, and enable the test only through the E2E runner's explicit `-e MAKERVERSE_TEST_DISPOSABLE_DATABASES=true` override. Compose defaults this opt-in to false. Maven was rerun after the correction: 12 tests, 10 passed, 0 failed, 2 PostgreSQL-gated skips.
- Fixed E2E cleanup label parsing to consume Docker inspect JSON. Ownership remains a required precondition to volume removal.
- Corrected the implemented API error handler to deduplicate and sort shape-validation field errors by pointer, code and message in Unicode scalar order, matching the existing API contract. Added a MockMvc regression case with duplicate constraints, multiple pointers and a supplementary-plane comparator assertion.

The cleanup fix passed PowerShell syntax parsing and safety-helper checks, including JSON parsing for owned, foreign, failed-inspection and malformed-inspection outcomes. The database test's safe naming/cleanup changes were separately reviewed in-session; Git has no history to authenticate reviewer authorship. Latest Maven result after the error-order fix is 13 tests, 11 passed, 0 failed, 2 skipped. PostgreSQL behavior remains unexecuted. No production auth/project/recovery API or studio behavior was implemented.

After the engine recheck again failed, a guarded `npm run test:e2e` rerun passed the safety suite and exited at the local-engine preflight with `No supported local Docker Desktop engine is available`; Compose startup did not run on this rerun and Playwright remained NOT RUN. The earlier Compose attempt is separately recorded above; its possible unique-project volume remains uninspectable until Docker recovers.

A direct `docker --context desktop-linux build --progress=plain --tag makerverse-backend-readiness:20261205 ./backend` attempt also exited 1 before build execution: the daemon `_ping` returned HTTP 500. The actual backend image and corrected allowlist inside an image therefore remain unverified.

## Decisions and readiness

The authoritative register remains unchanged: OR-01–OR-05 are resolved under the 2026-12-04 delegation at policy/design level; OR-06 is Conditional; OR-07 is Pending evidence; OR-08 is Pending independent review; OR-09 is Not authorized. This milestone made no owner decision and did not start OR-08.

The 28-day / 65–85-hour readiness baseline, complete V1 scope, and Paper → Book → Brick order are unchanged. Physical feasibility and workload experiments, participant sessions, owner visual-reference approval, detailed independent contract/security review, and production release evidence remain open. Historical fingerprint hash discrepancy remains unresolved; current fixture hashes are unchanged: `52BE1DABAF3D168384017341C74AB2E137AC34F8286E70788623B98E0E4B7565` and `27BCB85FA5EE4678E92951DF44B3E74BE150DECEA47DA502CCE18EAEB1997775`.

**Current decision: NOT READY — PHASE 7 NOT AUTHORIZED.** The repository-resolvable test wiring is prepared, but execution is genuinely blocked until Docker Desktop's existing Linux VM/network is restored. User/host action: restart the existing Docker Desktop normally and verify `docker info`, container listing and the `desktop-linux` context; if the VM still has no route, host administration must repair that existing Desktop VM/network. Do not factory-reset, prune, or delete data. After engine recovery, first inspect only resources labelled `makerverse-e2e-b845bd8650cb4e9aa8c4ace757001db5`, then rerun `npm run test:e2e` and retain its actual logs/artifacts.

## Final continuation check

After the completed Maven run above, a further `mvn -B verify` attempt began but did not complete: the forked Surefire JVM wrote `Corrupted channel by directly writing to native stream`; its dumpstream attributes this to Java-agent attach pipe access denied. The process was stopped without deleting or changing project data. This incomplete attempt is not counted; the last completed Maven result remains 13 tests, 11 passed, 0 failed and 2 PostgreSQL-gated skips. A repeat unit/build pass succeeded (`npm run test:unit`: 3/3; `npm run build`: success), as did `powershell -NoProfile -ExecutionPolicy Bypass -File scripts/test-e2e-safety.ps1`. Protected fingerprint hashes were rechecked and remain `52BE1DABAF3D168384017341C74AB2E137AC34F8286E70788623B98E0E4B7565` and `27BCB85FA5EE4678E92951DF44B3E74BE150DECEA47DA502CCE18EAEB1997775`.

A final read-only Docker check with host permission returned HTTP 500 from the Desktop engine `/info` API. A sandboxed check separately returned named-pipe access denied. Neither establishes a healthy engine; container/volume inventory, database, image, and Playwright remain unavailable. No additional Docker recovery action was attempted.

The sandbox's incomplete Maven attempt was followed by a host-permission `mvn -B verify`; it completed successfully: 13 tests, 11 passed, 0 failures, 2 skipped (`CoreSchemaPostgresIntegrationTest` and `PostgresMigrationUpgradeIntegrationTest`, both requiring real PostgreSQL). This confirms the forked-JVM pipe error was limited to the sandboxed run; it does not establish PostgreSQL integration behavior.
