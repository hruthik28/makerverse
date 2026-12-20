# Milestone 6.42 — PostgreSQL Integration and Independent Review

Date: 2026-12-04  
Overall result: **PARTIAL — host PostgreSQL/Docker integration and browser verification BLOCKED; Phase 7 NOT READY and unauthorized.**

## Scope and authority

This execution follows the owner's delegated authority dated 2026-12-04 and the source of truth in `AGENTS.md`, the readiness plan, decision register, API/data/security contracts, test strategy, release criteria, and Compose setup. It preserves the existing uncommitted checkout, all V1 scope, Paper → Book → Brick priority, and the 28-day / 65–85-hour planning baseline. No owner approval, feasibility result, participant evidence, or release authorization is inferred.

## Environment diagnosis and recovery result

Docker CLI 25.0.2 and Compose 2.24.3 are installed. The configured contexts are `default` (`npipe:////./pipe/docker_engine`) and `desktop-linux` (`npipe:////./pipe/dockerDesktopLinuxEngine`). `docker info` reported that the default pipe does not exist; the E2E runner's preflight found no daemon in either context. Docker Desktop is installed at `C:\Program Files\Docker\Docker\Docker Desktop.exe`. Windows service enumeration was denied by the host (`Cannot open Service Control Manager`). An elevated attempt to start `com.docker.service` also failed with `Cannot open 'com.docker.service' service`; no engine pipe became available.

The available command inventory found no local `psql`, `postgres`, `pg_ctl`, `initdb`, or installed PostgreSQL directory. No H2/SQLite or mock substitute was used. No Compose services were started, no database was created or migrated, and no existing Docker volume or user database was accessed or changed. Least-invasive next step: restore access to the already installed Docker Desktop service/engine through host administration, or provide an already-installed isolated PostgreSQL 17 instance with a disposable database. Do not reset Docker or reuse the protected project volume as test data.

## PostgreSQL migration and integration work

Independent source review found that V1's `app_user` CHECK constrained `registration_expires_at` by status but allowed inconsistent `email_verified_at` values. It also found that the role bootstrap did not explicitly revoke default `PUBLIC` database/schema privileges, despite the security design requiring revocation.

Corrections made:

- Added `backend/src/main/resources/db/migration/V2__enforce_app_user_verification_consistency.sql`. It requires pending users to have a null verification timestamp and non-null registration expiry, and active users to have a verification timestamp and null expiry. It does not rewrite legacy rows. A pre-existing inconsistent row will cause migration failure; writes must remain fenced while preflight/recovery is performed on an isolated copy.
- Updated `ops/postgres/init-roles.sh` to revoke all `PUBLIC` database and `public` schema grants, explicitly grant `CONNECT` to the app/migrator, schema `USAGE` to the app, and schema `USAGE, CREATE` to the migrator. Default table/sequence grants remain scoped to the app role.
- Extended `CoreSchemaPostgresIntegrationTest` to check successful V1/V2 history, app role denial of database `CREATE`/`TEMP` and schema `CREATE`, schema `USAGE`, acceptance of valid pending/active rows, and rejection of inconsistent state/timestamp combinations.

The integration test remains skipped because `MAKERVERSE_TEST_DATABASE_URL` is unavailable. V2 migration execution, clean startup, existing-data upgrade, data rollback, role privilege results, and cleanup are therefore **NOT RUN**, not passed. Before adopting V2 against any existing database, run read-only preflight on an isolated copy and resolve inconsistent rows under the approved migration recovery procedure. No actual database copy was available here.

## Commands and results

| Check | Command | Result |
| --- | --- | --- |
| Backend verification | `mvn -B verify` from `backend` (elevated after sandbox run stalled at the Java-agent access-denied point) | **BUILD SUCCESS**. 9 discovered, 8 passed, 1 skipped; the skipped test is `CoreSchemaPostgresIntegrationTest` because no test DB URL was configured. |
| Frontend units | `npm run test:unit` from `frontend` | **PASS**, 3/3. |
| Frontend production build | `npm run build` from `frontend` | **PASS**. |
| E2E lifecycle | `npm run test:e2e` from `frontend` | **BLOCKED** in runner preflight: Docker daemon unavailable on both contexts. Playwright did not run. |
| Docker context/engine | `docker context ls`; `docker context show`; `docker info`; `docker --context desktop-linux info` | Contexts exist; server unavailable because named pipes are absent. |
| Docker service | `Start-Service -Name com.docker.service` in an elevated command | **BLOCKED**: Windows denied access to the service. No reset/reinstall attempted. |
| Compose configuration | `docker --context desktop-linux compose -f compose.yaml config --quiet` | **PASS** for YAML/interpolation parsing only; it does not prove image availability, service startup, database health, or migrations. |
| E2E runner syntax | PowerShell parser for `frontend/scripts/test-e2e.ps1` | **PASS**. |
| API integration, migration fresh-start/upgrade, clean-start, responsive and accessibility checks | Not executed | **BLOCKED / NOT RUN**; no live backend/database was available. |

The E2E runner remains isolated: it selects a working local Docker context without changing the persistent context, uses a unique Compose project and disposable volume, creates process-local random secrets, waits for backend health, runs backend tests/migration/browser suite, and scopes teardown to that project. `reuseExistingServer` is false. Since Docker was unavailable, the full lifecycle and browser suite remain unverified. The UI is a prototype; its unit/build result is not production UI or studio-functionality evidence. No authentication, project/revision/recovery API, or cursor endpoint exists to exercise against a real DB.

## Independent security review

A separate read-only reviewer inspected the current code and requirements. The configured security-auditor role could not start because its model is unsupported. Repository Git history has no commits, so reviewer authorship cannot be authenticated through Git; do not describe this as a penetration test or authenticated independent audit.

Findings and dispositions:

| Severity | Finding | Evidence / disposition |
| --- | --- | --- |
| Medium | `app_user` status/verification timestamp mismatch was permitted. | `V1__core_schema.sql` allowed ACTIVE with null `email_verified_at` and PENDING with non-null `email_verified_at`. Added V2 invariant and PostgreSQL integration assertions. Runtime migration/test remains blocked. No authentication currently consumes the table. |
| Low / verification required | PUBLIC database/schema privilege defaults were not explicitly revoked in role bootstrap. | Added explicit revokes and narrowly-scoped grants in `ops/postgres/init-roles.sh`; integration assertions now check effective app privileges. Must be verified against PostgreSQL 17 after environment recovery. |
| Positive, source-level | Local app/frontend ports bind to loopback; exception handler returns generic errors and does not log exception details/stack. | `compose.yaml`, `ApiExceptionHandler.java`, and `ApiExceptionHandlerTest.java`. Maven regression test passed. |
| Not reviewable as implemented | Authentication, sessions, owner-scoped project APIs, cursor/recovery handlers, and studio workflows do not exist in the checkout. | No dynamic authorization, owner isolation, cursor, recovery, or production security claim is made. |

The independent review recommended adding the timestamp constraint and checking effective PostgreSQL privileges. The primary agent applied those corrections after the review; the reviewer did not perform a post-fix review. The integration evidence is still blocked. No further source vulnerability was reported in that review; this does not establish security completeness.

## Fingerprint discrepancy investigation

`Get-FileHash -Algorithm SHA256` was rerun for the protected JSON fixtures. Current values:

- `docs/CONFIGURATION_FINGERPRINT_VECTORS.json`: `52BE1DABAF3D168384017341C74AB2E137AC34F8286E70788623B98E0E4B7565`.
- `docs/CONFIGURATION_FINGERPRINT_INPUT_VECTORS.json`: `27BCB85FA5EE4678E92951DF44B3E74BE150DECEA47DA502CCE18EAEB1997775`.

The current values match the later recorded baselines. The Milestone 6.33 report recorded a different vector-file hash (`...6E70723B...`, versus current `...6E707886...`). I inspected the current Milestone 6.33/6.34/6.37/6.38/6.41 reports, current fixtures, and available repository state. There is no `HEAD`, commit history, alternate fixture copy, or backup in the inspected source that can establish whether the old value came from a prior fixture revision or a reporting error. The discrepancy is **unresolved provenance**, not a current-file mismatch against the later baseline. The protected vectors were not changed. Hash comparison does not verify canonicalizer correctness or rejection behavior.

## Remaining evidence protocols and gates

The project already has reusable, uncompleted studio evidence materials in [STUDIO_FEASIBILITY_READINESS.md](STUDIO_FEASIBILITY_READINESS.md) and [FEASIBILITY_EVIDENCE_RUNSHEETS.md](FEASIBILITY_EVIDENCE_RUNSHEETS.md). They define per-studio objectives, inputs/reference materials, procedures, measurable criteria, retained artifacts, failure records, and review fields. No experiments were run and no results are inferred. Execute in this order:

1. **Paper:** collect representative input/schema/profile/reference fixtures; run print-scale, sheet completeness, output/readback, and supported workload experiments. Retain source inputs, exact software/runtime versions, measured outputs, screenshots/photos with scale references, logs and pass/fail evaluation against the existing objective criteria.
2. **Book:** only after Paper, use representative page/sheet data and both binding references; measure page imposition, signatures, print scale, binding dimensions, completeness and workload. Retain input files, binding references, measured physical artifacts/photos, generated outputs, versions, logs and criterion-by-criterion result.
3. **Brick:** only after Book, use the approved generic catalogue/release fixtures and representative designs; verify catalogue pinning, placement limits, inventory/derivation behavior, output correctness and measured workload. Retain exact catalogue release, design/input data, generated outputs, measurements, logs and pass/fail record.

Actual physical printing/building, participant sessions, owner visual-reference approval, deployment capacity, and independent semantic/security review require their named people/equipment/evidence. The runsheets are protocols, not evidence. OR-06 remains conditional on isolated legacy preflight; OR-07 is pending feasibility evidence; OR-08 remains pending genuinely independent detailed review and required responses; OR-09 is not authorized.

## Gate-by-gate readiness

| Gate | Status | Evidence / limitation |
| --- | --- | --- |
| Documentation and traceability | PARTIAL | Current six-route cursor binding and 41 mappings reconciled in Milestone 6.41; historical 6.33 hash provenance remains unresolved. |
| Delegated decision closure | PARTIAL | OR-01–OR-05 selected under delegation; OR-06 conditional, OR-07 pending evidence, OR-08 pending independent review, OR-09 not authorized. |
| API/data-contract completeness | PARTIAL | Detailed contracts documented; no implemented API/persistence exists and OR-08 review is outstanding. |
| Implementation completeness | NOT READY | Shared scaffold only; auth, owner project persistence, recovery, cursor, and studio workflows absent. |
| PostgreSQL/migration verification | BLOCKED | No engine/server. Test skipped. V2 and role checks not run against PG. |
| API integration/browser verification | BLOCKED | No backend/database. Playwright did not execute. |
| Security review/runtime security | PARTIAL | Independent static source review completed with provenance limit; not penetration/runtime review. Migration/privilege assertions unverified; auth/ownership APIs absent. |
| Paper feasibility | NOT RUN | No physical or workload experiment. |
| Book feasibility | NOT RUN | No physical binding or workload experiment. |
| Brick feasibility | NOT RUN | No physical/catalogue/workload experiment. |
| Visual-reference approval | NOT OBTAINED | Requires owner review. |
| Participant validation | NOT RUN | Requires actual participants and retained evidence. |
| Release criteria | NOT MET | Required implementation, integration, security, feasibility, user, visual, and operations evidence absent. |
| Phase 7 authorization | NOT AUTHORIZED | OR-09 remains Not authorized; all mandatory readiness gates are not satisfied. |

## Files changed in this milestone

- `backend/src/main/resources/db/migration/V2__enforce_app_user_verification_consistency.sql` (new)
- `backend/src/test/java/com/makerverse/platform/persistence/CoreSchemaPostgresIntegrationTest.java`
- `ops/postgres/init-roles.sh`
- `docs/DATA_MODEL.md`
- `docs/SECURITY_DESIGN.md`
- `docs/TEST_STRATEGY.md`
- `docs/RELEASE_CRITERIA.md`
- `docs/PROJECT_STATUS.md`
- `docs/AUTHORITATIVE_READINESS_EXECUTION_PLAN.md`
- `docs/FINAL_PHASE_7_READINESS_ASSESSMENT.md`
- This report.

No fixture JSON, prior audit report, Docker volume, database, `.env` file, or Git history was modified. No file was staged or committed and no remote was configured. There is no Git `HEAD` commit, so branch/commit provenance cannot be established from this repository.

## Next action

Restore access to the already-installed Docker Desktop service (or provide a separately installed isolated PostgreSQL instance) without resetting or reusing protected data. Then run clean and upgrade migrations, PostgreSQL integration including the V2 and effective-privilege assertions, Compose health, backend/API checks, and the complete Playwright suite. Keep physical/user evidence and OR-08/OR-09 gates separate. **Phase 7 / Milestone 7 remains NOT READY and unauthorized.**
