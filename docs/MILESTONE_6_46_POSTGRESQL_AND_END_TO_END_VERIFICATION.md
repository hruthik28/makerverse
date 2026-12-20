# Milestone 6.46 — PostgreSQL and End-to-End Verification

**Date:** 2026-12-05  
**Outcome:** Isolated database and prototype browser checks passed; Phase 7 remains **NOT READY — NOT AUTHORIZED**.  
**Scope:** Runtime verification and narrowly scoped test-harness corrections. No Phase 7 or OR-08 feature implementation was started.

## Environment and preservation

Docker Desktop 4.27.1 was running under context `desktop-linux`; Engine 25.0.2 and Compose v2.24.3 were usable. The isolated test stack used PostgreSQL 17.12. Existing stopped project containers and their five existing named volumes were inventoried and preserved. A unique Compose project namespace was used for the test run. No reset, prune, volume deletion, database modification outside the disposable test stack, staging, commit, or remote configuration occurred.

The backend image built as `makerverse-backend-readiness:20261205-final`, digest `sha256:0b6ca4b514748c3b6bced714b36bd093b212e423005a1b502d43bc53bcace59e`, image size 345,257,005 bytes, configured user `10001:10001`. Java runtime reports `21.0.13.1`.

## Defects corrected

1. The backend Docker build context was only 29 bytes because `.dockerignore` excluded parent directories of explicitly allowed source files. Added directory traversal exceptions for `src/` and its descendants while retaining the exact-file allowlist. A real image build then succeeded and Docker copied the source tree.
2. Windows PowerShell 5.1 `Invoke-WebRequest` health polling failed with a null-reference error despite a healthy service. The guarded runner now uses `curl.exe`, requires HTTP 200 and verifies the JSON status/database values, with a final-probe diagnostic on timeout.
3. E2E cleanup omitted the Compose `tests` profile and left its unique exited migration-check container. Both cleanup paths now run `down --profile tests`; the final successful run removed its own test-profile resources.

## Executed verification

| Check | Result | Evidence / scope |
|---|---|---|
| Docker image build and metadata | PASS | Final backend image built; non-root UID/GID `10001:10001`; Java 21 runtime. |
| Fresh PostgreSQL database and migrations | PASS | Isolated PostgreSQL 17.12; Flyway V1, V2, V3 applied from empty DB. |
| Repeat migrations / migration history | PASS | Repeated migration completed with schema up to date; migration validation succeeded. |
| V1 existing-schema/data upgrade | PASS | Disposable UUID-named databases. Valid V1 records survived; inconsistent ACTIVE-without-verification state was rejected by V2 and rollback preserved records. No real user database was copied. |
| PostgreSQL suite in Compose | PASS | 13 tests, 13 passed, 0 failed, 0 errors, 0 skipped. Included `CoreSchemaPostgresIntegrationTest` and `PostgresMigrationUpgradeIntegrationTest`. |
| Database constraints and ACLs | PASS | Assertions covered registration/verification consistency (SQLSTATE 23514), expected tables/history, indexes, composite foreign keys, owner/studio FK mismatch rejection (SQLSTATE 23503), `PUBLIC` revocations, app grants, and runtime-role denial of database/schema create and Flyway-history access. |
| Host Maven `verify` | PASS with gated skips | 13 tests, 11 passed, 0 failed, 2 skipped because the host invocation did not receive the isolated Compose database variables. Both gated classes separately ran in Compose and passed. |
| Frontend unit tests | PASS | 3/3. |
| Frontend production build | PASS | `npm run build`. |
| Playwright against live app + PostgreSQL | PASS | 6/6. Health proxy/failure, primary route console/page errors, keyboard focus and sampled contrast, prototype route behavior, dashboard sample create/filter, tablet/small viewport. |
| E2E safety regression checks | PASS | PowerShell safety/parser checks passed after runner edits. |
| Cleanup | PASS | No `makerverse-e2e-*` containers, volumes, or networks remained. Pre-existing project resources were preserved. |

Commands executed included `docker --context desktop-linux version`, `docker compose` config/build/up/logs/exec/down operations through `npm run test:e2e`, the direct backend `docker build`, `mvn -B verify`, `npm run test:unit`, `npm run build`, and `npm run test:e2e`. The E2E runner owns the exact Compose commands and logs. Playwright results are in `frontend/test-results/.last-run.json` and visual samples in `frontend/test-results/visual/`.

The first image build failed as described above. The first guarded E2E attempt exposed the health-probe issue; a later successful run exposed cleanup omission. Each was corrected and the final full E2E run passed. The final Playwright result file reports `passed` with no failed tests.

## Changed files

- `backend/.dockerignore` — permit traversal to the exact source allowlist.
- `frontend/scripts/test-e2e.ps1` — robust health probe and profile-aware cleanup.
- `backend/src/test/java/com/makerverse/platform/persistence/CoreSchemaPostgresIntegrationTest.java` — additional index/FK/ownership consistency assertions.
- `docs/MILESTONE_6_46_POSTGRESQL_AND_END_TO_END_VERIFICATION.md` — this evidence record.
- `docs/PHASE_7_ELIGIBILITY_READINESS_ASSESSMENT.md`
- `docs/FINAL_PHASE_7_READINESS_ASSESSMENT.md`
- `docs/PROJECT_STATUS.md`
- `docs/TEST_STRATEGY.md`
- `docs/RELEASE_CRITERIA.md`
- `docs/AUTHORITATIVE_READINESS_EXECUTION_PLAN.md`

The two protected fingerprint fixtures were not changed. Their recorded current hashes remain vectors `52BE1DABAF3D168384017341C74AB2E137AC34F8286E70788623B98E0E4B7565` and input vectors `27BCB85FA5EE4678E92951DF44B3E74BE150DECEA47DA502CCE18EAEB1997775`. The historical Milestone 6.33 discrepancy remains unresolved; no new provenance evidence was found.

## Security and independent review

Runtime database ACL and integrity assertions passed. This is not a penetration test. No authenticated independent full security review was obtained in this milestone. Existing narrow static-review notes remain limited in scope, and repository history has no commits with which to authenticate authorship. Production authentication, authorization, owner-isolation, recovery, and cursor APIs are not implemented, so those runtime paths were not tested.

## Remaining gates

- **Implementation (repository work, but gated):** backend still lacks production authentication/account lifecycle, project/revision APIs, recovery/cursor behavior, and Paper/Book/Brick workflows. The task constraints prohibit starting Phase 7 or OR-08 implementation here.
- **Independent review:** complete the required semantic/security review with review identity and scope recorded; no independent full review is claimed.
- **Physical feasibility:** Paper F-01, then Book F-02, then Brick F-03, with shared workload F-05 as specified in the runsheets. No physical results were collected.
- **Participant validation:** required maker/user studies have not occurred.
- **Owner visual reference:** no explicit approve/change/defer record exists.
- **Historical provenance:** the Milestone 6.33 fixture-hash discrepancy remains unresolved because no Git history or authoritative historical fixture copy was available.
- **Authorization:** OR-08 remains pending its actual review criteria; OR-09 remains not authorized. Phase 7 and release are not authorized.

Frontend/browser results are prototype verification only. Sample project behavior in the dashboard test is local prototype state, not persistent project API functionality. The checks do not establish production accessibility certification, studio correctness, release readiness, or physical feasibility.

## Final readiness

**NOT READY — PHASE 7 NOT AUTHORIZED.** The previously infrastructure-blocked repository verification is now complete for the implemented database foundation and prototype. The application feature, independent review, physical, participant, visual-reference, and authorization gates remain unsatisfied. Paper → Book → Brick priority, complete approved V1 scope, and the 28-day / 65–85-hour readiness baseline are preserved.
