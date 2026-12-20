# Milestone 6.41 — Delegated Decision and Verification Recovery

Date: 2026-12-04  
Status: **completed where safe and locally verifiable; Phase 7 NOT READY and unauthorized**

## Authority and scope

This record follows the owner's explicit delegation dated 2026-12-04. Decisions below are recorded as delegated technical/policy choices, not as fabricated owner approval. External, physical, user, runtime, and production-security evidence remains a separate gate. Paper → Book → Brick priority, the approved V1 scope, and the 28-day / 65–85-hour planning baseline are unchanged.

No studio algorithms, production authentication, persistence workflows, production deployment, feasibility result, user feedback, or release authorization is claimed.

## Cursor correction and traceability reconciliation

The latest repository contains the Milestone 6.39 correction report, [OD_R3_OD_R4_CURSOR_CONCRETE_RESOURCE_BINDING_CORRECTIONS.md](OD_R3_OD_R4_CURSOR_CONCRETE_RESOURCE_BINDING_CORRECTIONS.md), but no Milestone 6.40 report. The earlier user-reported 6.40 completion therefore had no corresponding repository artifact. Comparing the actual contracts shows the resource-binding correction itself is present; the missing item is provenance/reporting, not an absent route correction. The issue is recorded here rather than duplicating completed edits.

The API, data model, and security clauses bind the integrity-protected cursor to the concrete resource for all six cursor-backed collections:

| Cursor-backed resource | Bound concrete resource identity |
| --- | --- |
| `GET /projects` | Authenticated owner's project collection |
| `GET /studios/{studio}/templates` | Studio identifier |
| `GET /studios/{paper|book}/profiles` | Studio identifier |
| `GET /studios/brick/catalogue` | Immutable catalogue release identifier |
| `GET /projects/{projectId}/revisions` | Canonical concrete project UUID |
| `GET /mutation-recovery` | Authenticated owner's recovery collection |

The server independently performs authentication and resource authorization. Same-owner reuse against another accessible project is rejected as `400 VALIDATION_FAILED` at `/cursor` before page data is returned. A missing or foreign-owned project is masked as `404 PROJECT_NOT_FOUND` before cursor comparison. A cursor claim never grants access. The API's route template, concrete path parameter, normalized filters, ordering, limit, position, version, expiry, and integrity requirements remain aligned with this rule.

FLT-07, FLT-08, FLT-09, and FLT-10 cover initial/page continuation, foreign-owner masking, live pagination using the actual returned opaque token, and same-owner cross-project rejection. The fixture catalogue contains 14 cursor fixture IDs, including the project-positive and project-mismatch controls. The current matrix has 95 unique IDs (94 earlier IDs plus FLT-10). These are documentation-defined cases; runtime cursor isolation and cryptographic correctness are unverified.

A fresh read-only traceability review inspected all 41 original scenario rows, primary mappings, and supporting cases individually. Every original ID is mapped to existing cases, and no required branch was identified as dropped. CPY-04 is currently an unavailable/rejection case; its former conditional-success intent is represented by CPY-10 as hypothetical test data. OR-02 policy is now selected under delegation, but copy activation still depends on feasibility evidence and the required tuple set. This mapping review is static documentation review, not execution of the cases.

## Delegated decisions OR-01–OR-09

The authoritative rationale and alternatives are recorded in [DELEGATED_DECISION_RECORD_2026-12-04.md](DELEGATED_DECISION_RECORD_2026-12-04.md). The current dispositions are:

| ID | Disposition | Decision / remaining gate |
| --- | --- | --- |
| OR-01 | Resolved under delegation | Use durable owner-scoped, content-free recovery records and fresh-session discovery; `intentId` is a locator, not a mutation identity. Do not generate a new identity while an outcome is unresolved. Implementation, retention, and security evidence remain gates. |
| OR-02 | Resolved under delegation | Require independently validated destination compatibility; ArchiveOnly material cannot create an editable current head. Activation waits for supported Paper/Book/Brick tuples and feasibility. CPY-10 remains explicitly hypothetical. |
| OR-03 | Resolved under delegation | `Mutation-Not-After` is immutable per logical mutation, at most five minutes in the future; database time trust bound is 100 ms; SAVE receipt TTL is 24 hours; no application retry; unresolved evidence retained until resolved; terminal evidence retained at least 30 elapsed days after the later of terminal transition or receipt expiry; `R_recent` is inclusive over terminal `stateChangedAt` for 30 days. CREATE/COPY receipt policy is not changed. Clock, durability, cleanup, and implementation evidence remain gates. |
| OR-04 | Resolved under delegation | Retain `MAKERVERSE-CONFIG-CANON-1`, all 38 positive vectors, and all 17 rejection vectors unchanged. Production implementation/cross-runtime verification remains a gate. |
| OR-05 | Resolved under delegation | Select versioned AES-256-GCM cursor framing, 256-bit managed key, 96-bit unique nonce, 128-bit tag, key ID, AAD `MAKERVERSE-CURSOR-1\0<kid>`, 15-minute maximum lifetime, deploy-managed keys, 90-day rotation and immediate revocation on suspected compromise. Provider, nonce uniqueness, rotation/revocation operation, independent security review, and production activation require evidence. Synthetic HMAC fixtures remain non-production. |
| OR-06 | Conditional | Legacy migration/retention choice is conditional on a complete preflight against an isolated existing-data copy; no destructive cleanup or live migration occurred. |
| OR-07 | Pending evidence | Studio feasibility and supported compatibility tuples are not inferred. Collect evidence Paper first, then Book, then Brick. |
| OR-08 | Pending independent review | Detailed OD-R3/OD-R4 semantic contract review and required approvals have not been completed. |
| OR-09 | Not authorized | Phase 7 / Milestone 7 and production implementation remain unauthorized. |

These selections close ordinary design choices under the delegated hierarchy only. They do not assert that the owner separately approved implementation, production cryptography, studio capability, or release.

## Verification environment recovery

Docker Desktop is installed. Its service could not be started by this process: the service start attempt returned access denied, and neither the default nor `desktop-linux` context had an available Docker engine pipe. The isolated E2E runner now detects this before creating Compose resources and exits without touching data. No Docker containers, volumes, databases, or existing project data were modified. No standalone PostgreSQL server or `psql`/`initdb`/`pg_ctl` tools were available, so there was no safe equivalent PostgreSQL integration environment.

The test runner uses a unique disposable Compose project and volume, random process-local secrets, health polling, migrations, backend checks, browser execution, and scoped cleanup when Docker is available. It disables Vite server reuse to avoid attaching to an unrelated process. A live run remains blocked by the unavailable host Docker service.

### Commands and observed results

| Check | Command / method | Result |
| --- | --- | --- |
| Maven | `mvn -B verify` (outside the restricted sandbox after the sandboxed Java agent launch failed with access denied) | **BUILD SUCCESS**; 9 tests discovered, 8 passed, 1 PostgreSQL integration test skipped because `MAKERVERSE_TEST_DATABASE_URL` was unavailable. |
| Frontend unit tests | `npm run test:unit` in `frontend` | **PASS**, 3/3. |
| Frontend production build | `npm run build` in `frontend` | **PASS**. |
| Compose syntax/interpolation | `docker --context desktop-linux compose -f compose.yaml config --quiet` | **PASS** as configuration validation only; no services started. |
| E2E runner parsing | PowerShell parser against `frontend/scripts/test-e2e.ps1` | **PASS**. |
| Playwright E2E | `npm run test:e2e` in `frontend` | **BLOCKED** at Docker preflight because neither Docker context had a running daemon. Playwright did not execute in this run. |
| Docker / PostgreSQL | Service and engine availability inspection/start attempt | **BLOCKED** by service access denial and missing engine pipes. No fresh DB, existing-data copy, migrations, or PG integration run. |
| API integration / migration / clean start / existing-data upgrade / responsive / accessibility checks | Not run | **BLOCKED / not evidenced** because backend and database services could not be started. |

An earlier historical Playwright run reported four passed and two failed because the backend was not listening on port 8080. This is not a current successful run and is not counted as a pass. The current runner lifecycle was changed, but cannot be validated end-to-end until Docker is available.

## Security review and concrete changes

The configured security-auditor agent could not start because its requested model was unavailable. A separate read-only static reviewer was used; independent authorship cannot be authenticated from Git because this repository has no commits. This was not a penetration test or an authenticated independent security audit.

The static review found wildcard-bound local Compose ports and exception logs that emitted exception details/stack traces. Compose app/frontend ports are now loopback-only. API exception logging now records trace ID and exception class without exception messages or stack traces; a regression test asserts sensitive exception text is absent from logs and that the client problem body has no unintended added property. The reviewer also identified a future database constraint needed before authentication consumes `app_user`: ACTIVE/PENDING verification timestamps can currently be inconsistent under the existing CHECK. No authentication feature currently consumes that table; add a migration constraint before such a feature is implemented.

No independent review confirmed production key custody, cursor crypto behavior, authorization implementation, owner isolation, or penetration resistance. The application currently has no authentication/session/owner-scoped project persistence API to review dynamically.

## Evidence and protected baselines

Current SHA-256 values read without modifying the protected fixture JSON files:

| File | Current SHA-256 | Comparison |
| --- | --- | --- |
| `docs/CONFIGURATION_FINGERPRINT_VECTORS.json` | `52BE1DABAF3D168384017341C74AB2E137AC34F8286E70788623B98E0E4B7565` | Matches the later recorded baseline. The Milestone 6.33 report contains a different historical hash (`...6E70723B...`); the discrepancy remains unexplained and is preserved as a provenance issue. |
| `docs/CONFIGURATION_FINGERPRINT_INPUT_VECTORS.json` | `27BCB85FA5EE4678E92951DF44B3E74BE150DECEA47DA502CCE18EAEB1997775` | Matches its recorded baseline. |

Hash equality establishes byte identity against the compared baseline only. It does not establish canonicalizer correctness, runtime rejection behavior, production cursor security, or feasibility. Acceptance cases and synthetic cursor/recovery fixtures are documentation-only and have not been executed. The 38 positive fingerprint expectations and 17 rejection definitions were not changed.

## Changed files

Application/test/configuration changes:

- `compose.yaml`
- `backend/src/main/java/com/makerverse/platform/api/ApiExceptionHandler.java`
- `backend/src/test/java/com/makerverse/platform/api/ApiExceptionHandlerTest.java`
- `frontend/package.json`
- `frontend/playwright.config.ts`
- `frontend/scripts/test-e2e.ps1`

Decision, contract, readiness, and tracking updates:

- `docs/DELEGATED_DECISION_RECORD_2026-12-04.md` (new)
- `docs/API_SPECIFICATION.md`
- `docs/DATA_MODEL.md`
- `docs/SECURITY_DESIGN.md`
- `docs/UX_FLOWS.md`
- `docs/SCREEN_SPECIFICATIONS.md`
- `docs/TEST_STRATEGY.md`
- `docs/RELEASE_CRITERIA.md`
- `docs/CONFIGURATION_FINGERPRINT.md`
- `docs/RECOVERY_ACCEPTANCE_FIXTURES.md`
- `docs/OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md`
- `docs/OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md`
- `docs/OWNER_DECISIONS.md` (authoritative decision register, current delegated dispositions)
- `docs/OWNER_DECISIONS_REQUIRED.md`
- `docs/OPEN_QUESTIONS.md`
- `docs/IMPLEMENTATION_READINESS.md`
- `docs/PROJECT_STATUS.md`
- `docs/IMPLEMENTATION_PLAN.md`
- `docs/OWNER_DECISION_IMPLEMENTATION_PLAN.md`
- `docs/AUTHORITATIVE_READINESS_EXECUTION_PLAN.md`
- `docs/FINAL_PHASE_7_READINESS_ASSESSMENT.md`
- This report.

Protected fingerprint JSON fixtures and historical audit reports were not edited. No database files or volumes were touched.

## Remaining blockers, in dependency order

1. **Local verification environment:** host/service administrator access is needed to make Docker Desktop's existing engine available, or a separately installed/approved isolated PostgreSQL environment must be provided. Then execute Compose health, fresh migrations, migration validation against a safe existing-data copy, PostgreSQL integration, API integration, clean-start/upgrade, and complete Playwright E2E. No existing volume may be reset or removed.
2. **Independent contract/security evidence:** obtain a fresh independent semantic OD-R3/OD-R4 review and an independent security review after all findings are resolved. Repository history has no commits, so authorship independence must be established outside Git if required.
3. **Studio feasibility and workload evidence:** complete objective Paper experiments first, then Book, then Brick; validate admission/workload limits, cross-studio users, and visual references. The evidence templates remain plans, not results.
4. **Legacy migration:** resolve OR-06 only after safe preflight and recovery evidence on an isolated copy.
5. **Implementation and release gates:** decoder, persistence, clock/watermark, recovery, cursor, crypto provider, authorization, browser recovery, and accessibility behavior still require implementation tests and release evidence. OR-09 remains not authorized.

The 28-day / 65–85-hour baseline and studio priority remain unchanged; no estimate or scope was silently revised.

## Repository and authorization status

The Git index is unchanged; no commit or remote was created. The repository has no `HEAD` commit, so commit-based provenance and authorship comparison are unavailable. All worktree content is currently reported as untracked by Git; this is the pre-existing repository state observed during the task, and nothing was staged. Docker data and database volumes remain untouched.

**Phase 7 / Milestone 7: NOT READY and NOT AUTHORIZED.** OR-08 has not started. The report records work performed under delegated technical decision authority; it does not satisfy external evidence or authorize production implementation/release.
