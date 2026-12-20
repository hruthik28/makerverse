# MAKERVERSE Owner Decision Implementation Plan

**Prepared:** 2026-12-02  
**Status:** OD-R1–OD-R4 are **Approved with edits** as directions. Their technical prerequisites and verification remain open. OD-R5 is approved and completed.
**Scope:** Foundation decision implementation planning. This document authorizes no application, migration, schema, or Compose changes. Git initialization was authorized separately by the owner with the precise R5 scope recorded below.

## Purpose and guardrails

**Phase 7 / Milestone 7 is NOT READY and has not been authorized to start.** Use the review package to record choices and the checklist to assess independent evidence. Earlier foundation authorization does not supply production implementation authorization.

[Owner review package](OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md) · [Studio feasibility](STUDIO_FEASIBILITY_READINESS.md) · [Independent re-audit checklist](OD_R3_OD_R4_FINAL_REAUDIT_CHECKLIST.md).

This plan translates the [recorded owner approvals](OWNER_DECISIONS_REQUIRED.md#owner-approvals--2026-12-03) into future work. Resolve the applicable technical prerequisites and obtain separate implementation authorization before changing code or infrastructure.

Preserve the complete Paper, Book, and Brick V1 scope and priority (**Paper → Book → Brick**). Keep the approved 28-calendar-day / 65–85-hour feasibility/readiness planning baseline; this decision work does not assert that all three studios fit. Under the owner-approved AI-only V1 acceptance decision dated 2026-12-10, participant observation is replaced by documented AI-assisted analysis, synthetic scenarios, automated usability/accessibility checks, and reproducible software verification. Production studio algorithms/workflows remain behind revised digital-feasibility, security/privacy/accessibility/operational verification, re-estimation, applicable physical-claim restrictions, and separate explicit Phase 7 authorization.

## Decision dependency map

| Decision | Prerequisites | Can proceed independently after approval? | Downstream blockers |
|---|---|---|---|
| OD-R1 — Mailpit | Select exact image version and digest and settle the smoke runner | Independent of studio schemas | T02 local capture evidence |
| OD-R2 — versions | Pin PostgreSQL 17 minor, digest and platform. Verify Boot 4.2.0 before adoption | Independent of studio contracts | T02 reproducibility and compatibility evidence |
| OD-R3 — API registry/contracts | Finalize and review routes, schemas, capabilities, draft rules, version handling and errors | Review can proceed independently of the runtime upgrade | T03 contracts and typed T05 clients. Provides OD-R4 field inputs |
| OD-R4 — persistence/fingerprints | Finalize R3 fields, schema compatibility, canonical bytes, provenance and transaction rules. Approve golden vectors and specify tests before implementing the canonicalizer | Final storage design depends on R3 | T04 migration and repository work plus T03/T05 save contracts |
| OD-R5 — Git source | **Approved and executed:** local repository initialized at existing project root; no remote/commit by explicit scope | Initialization is complete; a clean clone still depends on a separate owner-controlled initial commit | Literal T02 clean-checkout evidence remains open; no remote/source provenance is claimed |

**Critical path:** Resolve the exact pins and verify the runtime and local capture under separate authorization. Finalize and review OD-R3 before settling OD-R4 storage and fingerprint details, then implement and verify the applicable T03–T05 work. T02 clean-checkout evidence separately requires an owner-controlled initial commit.

## OD-R1 — Mailpit setup and smoke test

**Execution record (2026-12-03):** Mailpit v1.34.1 was pinned and verified on the local engine with one synthetic email. See [runtime verification](RUNTIME_PREREQUISITE_VERIFICATION.md) for actual commands and coverage.

### Conditional file impact

**Existing files:** `compose.yaml`, `.env.example`, `README.md`, `backend/pom.xml`, `backend/src/main/resources/application.yml`, backend test tree under `backend/src/test/java/com/makerverse/`.  
**Proposed changes after approval:** add an isolated `mailpit` service to `compose.yaml`; expose UI/API only on `127.0.0.1:8025`; keep SMTP port `1025` private to Compose; use an approved exact Mailpit version plus digest. Add only non-secret host/port variables if the project needs configurable sender settings. Document start/smoke commands in `README.md`. Add a test-only SMTP probe, provisionally `backend/src/test/java/com/makerverse/platform/mail/MailpitSmtpSmokeTest.java`, using JDK networking (no application mail dependency). If the existing `backend-tests` service can run it safely, extend that test profile; otherwise create a narrowly scoped one-shot smoke profile/service only if the owner approves it. Do not create application mail sending, SMTP relay, production credentials, or an unapproved mail library.

### Smoke-test acceptance criteria

1. Start the stack and Mailpit in a disposable Compose project. Inspect resolved config and running port mappings to confirm SMTP has no published host port and the UI binds only to loopback. Confirm the host cannot connect to this service over SMTP.
2. The test waits for Mailpit's HTTP API and SMTP listener with bounded retries/timeouts. A missing service produces a useful failing test, not a skipped pass.
3. Send one uniquely identified synthetic email to an `example.invalid` recipient over internal SMTP. Keep real user and production email data out of the capture service and verify that relay and forwarding are disabled.
4. Poll Mailpit's API until exactly one matching capture appears. Assert the recipient, subject and a stable non-empty message ID.
5. Clean up by deleting only that test message or by disposing of the smoke run's isolated Mailpit storage. Do not clear shared developer capture data.
6. Record exact command, Compose project name, image tag/digest, SMTP/API readiness, captured message result and exit status. No test is claimed passed until executed.

**Risks:** Mailpit's default SMTP is plaintext/no-auth, so network isolation and no published SMTP port are acceptance requirements. Pin/digest drift can affect reproducibility. A smoke probe only verifies capture; it does not prove application email delivery or hosted email operations.

## OD-R2 — Spring Boot/PostgreSQL compatibility verification

**Execution record (2026-12-03):** PostgreSQL 17.12 was pinned and verified on the existing development volume. Boot 4.2.0 passed in isolation and was later adopted in the main workspace. See [workspace adoption](RUNTIME_PREREQUISITE_VERIFICATION.md#main-workspace-adoption).

### Conditional file impact

**Existing files:** `backend/pom.xml` (Spring Boot parent 4.2.0), `backend/Dockerfile`, `compose.yaml` (pinned PostgreSQL 17.12 and optional Mailpit), `backend/src/main/resources/application.yml`, `backend/src/main/resources/db/migration/V1__core_schema.sql`, and `backend/src/test/java/com/makerverse/platform/` including `CoreSchemaPostgresIntegrationTest.java`; frontend proxy verification is in `frontend/tests/prototype.spec.ts`.  
**Conditional runtime changes:** Test the `4.2.0` Maven parent in isolation. Adopt it only after the complete gate passes. Keep the existing pin and record failures if compatibility fails. Keep all tests intact. Pin the PostgreSQL image by exact supported 17.x minor, digest and platform. Preserve Java 21 and the existing migration unless separate approved work requires a schema change.

### Ordered verification sequence

1. Record current baseline: Java/Maven/Postgres versions, current test results, existing dependency tree and image digests. Work from an owner-approved clean source/clone when available (R5); do not claim clean checkout before then.
2. Review Spring Boot's official upgrade guide and 4.0→4.1→4.2 release notes. Inventory every managed dependency change from the parent/BOM, including Spring MVC/validation/JDBC, Flyway integration, PostgreSQL JDBC driver, test framework and embedded server. Identify removed/deprecated configuration and changed auto-configuration before editing.
3. In a disposable local source copy or an owner-authorized checkout, set the `backend/pom.xml` parent to the verification candidate (`4.2.0`), keeping the workspace pin provisional until the gate passes. Compare resolved dependency trees and run `mvn -B clean verify` including the backend unit and API suites.
4. Build the backend Docker image and run the full Compose path against the approved PostgreSQL 17 minor/digest. Start from a unique fresh database volume; prove Flyway V1 executes, health becomes ready, runtime role remains DML-only, and no migration ordering changes.
5. Run the PostgreSQL-backed integration suite, then run the frontend unit suite and Playwright against the live frontend/backend proxy. Verify health, error handling, and existing prototype paths; inspect browser console/page errors.
6. Repeat the clean-install/build/test sequence from the clean clone, recording commit SHA, image digests, tool versions, commands, exit codes and test counts. If dependency migration or behavior differs, stop and report rather than silently changing versions or architecture.
7. For PostgreSQL, verify the exact minor tag, digest, target platform and reported server version. Confirm the same-major upgrade on a disposable volume initialized with the baseline stack and synthetic data. Check that the synthetic data, Flyway history and runtime grants survive restart. Review relevant minor release notes and record the recovery procedure. Adopt Boot `4.2.0` only after the full compatibility gate passes. On failure, keep `4.0.0` provisional and return the failing evidence for review. Record any unavailable clean checkout as an open T02 criterion.

**Risks:** Spring Boot 4.2.0 is a new minor line relative to the scaffold, with managed dependency changes; toolchain minimums alone do not establish compatibility. The database tag and digest can become stale and must be refreshed through owner-reviewed updates. Any incompatibility discovered is evidence requiring a new decision, not permission for an unapproved downgrade or architecture change.

## OD-R3 — Typed studio registry and API contracts

### Conditional file impact

**Existing documents/code:** `docs/API_SPECIFICATION.md` is marked proposed; `docs/ARCHITECTURE.md`, `docs/DATA_MODEL.md`, `backend/src/main/java/com/makerverse/platform/api/ApiExceptionHandler.java`, `backend/src/main/java/com/makerverse/platform/api/RequestTraceFilter.java`, and `backend/src/test/java/com/makerverse/platform/api/RequestValidationApiTest.java`. Current backend has no studio registration modules. Frontend API boundary exists at `frontend/src/api/client.ts`; current UI is still a prototype.

**Proposed new backend files after approval:** shared `platform/studio/StudioId.java`, typed registration/registry interfaces under `platform/studio/`, plus distinct Paper, Book and Brick schema/registration types under studio-specific packages. Route/controller files should be added only for approved contract routes. **Proposed tests:** registry unit tests assert exactly three registrations and isolated config types; API contract tests exercise valid registration, unknown ID, unsupported schema and derivation version, malformed schema, stable Problem Details and trace correlation. Keep feature/domain algorithms out of this foundation change.

**Proposed frontend files after approval:** typed response/request definitions in `frontend/src/api/` and studio-specific API model modules under `frontend/src/studios/{paper,book,brick}/` only to the extent supported by approved schemas. Extend `frontend/unit-tests/api-client.test.ts` for safe typed mapping and compatibility errors. Add no local geometry or authoritative validation.

**Documents to reconcile after approval:** `API_SPECIFICATION.md`, `ARCHITECTURE.md`, `DATA_MODEL.md`, `TASK_BREAKDOWN.md`, `TEST_STRATEGY.md`, and `PROJECT_STATUS.md`. Preserve all PRD-approved Paper families, both Book bindings, and Brick catalogue/inventory/instruction scope; capability descriptors must describe approved support, not reduce it or pre-claim feasibility.

**Risks:** enum casing in existing examples differs by route conventions; unknown stored-schema read behavior and stable error details are not yet settled. T04 physical columns depend on these field schemas. Avoid a too-general interface that makes studio algorithms depend on one another.

## OD-R4 — Relational snapshots, canonicalization and save transactions

### Conditional file/migration impact

**Existing files:** `backend/src/main/resources/db/migration/V1__core_schema.sql` is the only current migration and defines core metadata, not studio snapshots; `backend/src/main/java/com/makerverse/platform/persistence/FlywayMigrationRunner.java`; `backend/src/test/java/com/makerverse/platform/persistence/CoreSchemaPostgresIntegrationTest.java`; API tests; frontend `client.ts` and unit tests.

**Conditional migration and repository changes:** Once the detailed R3/R4 contracts are finalized and implementation is authorized, add an additive Flyway migration (candidate `backend/src/main/resources/db/migration/V2__studio_revision_inputs.sql`), JDBC mappings and owner-scoped revision repositories. Preserve migration DDL and runtime DML separation. Add canonicalization code only after the owner approves the per-studio golden vectors and the tests are specified.

**Proposed tests:** `ConfigurationCanonicalizerTest` for exact bytes and digest; per-studio serialization tests; `ProjectRevisionRepositoryPostgresIntegrationTest` for owner isolation, append-only rows, version uniqueness, atomic project/current-pointer/revision/snapshot updates, rollback injection after each insert/update phase, idempotency atomicity where included by approved API, and live two-writer conflict; runtime role privilege regression. Test against PostgreSQL via Compose, not mocks alone. Frontend must treat the fingerprint as opaque and must not implement an independent authoritative hash.

### Canonical fingerprint tests

Use the [canonical profile](CONFIGURATION_FINGERPRINT.md), [golden vectors](CONFIGURATION_FINGERPRINT_VECTORS.json), and the [test strategy](TEST_STRATEGY.md#od-r3-and-od-r4-contract-verification). Approve the vectors before canonicalizer implementation.

### Transaction and concurrency verification order

1. Verify owner-scoped load and lock: owner reads own project/revision; a second owner sees the same not-found response as an absent ID and cannot read/modify/copy it.
2. Verify valid expected-version save inserts one immutable parent revision plus exactly one correct subtype snapshot and advances the pointer atomically.
3. Inject constraint/service failures after parent insert, subtype insert and pointer update; assert transaction rollback leaves no partial revision, subtype row, pointer advance, or idempotency result.
4. Race two PostgreSQL transactions saving the same expected version. Exactly one may append; the other gets the stable conflict and leaves no partial write. Verify different projects are not unnecessarily serialized.
5. Verify duplicate revision/version/subtype protection, exact fingerprint persistence, current revision retained, stale conflict recovery contract, and runtime role has no DDL privilege.

**Risks:** schema breadth depends on unresolved exact domain fields; JSONB overuse can weaken constraints; canonicalization changes can invalidate fingerprints; migration evolution and old-version readability require explicit forward-compatibility policy. Keep a canonicalization profile version and test against immutable golden fixtures. No `V2` is authorized by this planning document.

## OD-R5 — Source of truth and safe Git verification

### Conditional files/operations

**Approved and executed scope:** initialize local Git in the existing root `the repository root`, preserving all files. No GitHub/GitLab repository or remote is to be created/configured; no initial commit is to be created; no existing work may be discarded, reset, overwritten, cleaned, or staged automatically. Existing local files are the source of truth. The repository now exists on branch `master`; its index is empty and it has no commit or remote. This is not yet a clean-checkout test source.

Any future initial commit remains a separate owner-controlled action. Only after the owner explicitly directs that action may an owner-reviewed commit be created. A clean clone can then be prepared from that commit if desired. Do not configure a remote unless separately requested; do not stage or commit automatically.

Clean-checkout evidence requires a commit selected/approved by the owner, then the version-approved dependency/build/test sequence, Compose startup with unique disposable project and database volume, fresh Flyway migration, health checks, PostgreSQL integration tests, and Playwright against the live app. Record the exact commit SHA and logs/results. The current no-commit repository remains explicitly short of this criterion.

**Execution evidence:** `.gitignore` was expanded while preserving prior rules. It ignores environment files except `.env.example`, private keys, Java/Node outputs, local DB files/data paths, caches, test reports, logs, OS/editor temporary files. Checks confirmed `.env.example` is not ignored, `.env` and dependency/build/test outputs are ignored. No actual `.env`, credential/key file, or local database directory was found. The named Compose database volume is Docker-managed outside the repository tree. Existing tracked-source candidate count remained 65 before and after initialization.  
**Risks:** there is no commit or remote, so this local repository alone cannot prove checkout reproducibility or source provenance. All current project files are untracked; an eventual initial commit requires explicit owner selection/review. Keep local database volumes and secrets outside the repository.

## Work that can proceed independently

### Before separate implementation authorization

- Documentation reconciliation and test-plan preparation, including this decision map and the vector matrix, can proceed without changing code or making a product choice.
- Existing health/API-client foundation work can continue only within its current approved scope and without guessing studio/save contracts. This plan does not start that work.
- Paper/Book/Brick feasibility planning and user-research preparation remain separate gates; they do not require these foundation contracts, but no studio implementation is started here.

### After individual decisions

- R1: local Mailpit service and synthetic SMTP capture test can proceed independently of studio contract work.
- R2: Boot/Postgres pin update and compatibility matrix can proceed independently of API and studio schema decisions.
- R5: local repository initialization is complete. A future clean clone remains blocked until the owner authorizes an initial commit; no remote is part of the approved scope.
- R3: typed registry and stable contract tests can proceed once R2/T02 baseline is usable; final persistence design still needs R4.
- R4: golden vector implementation and PostgreSQL persistence tests require approved R3 schemas and R4 canonical rules; no guessed tables can be implemented ahead of them.
- T05: general shell/accessibility/unit coverage remains independent; studio API types and save/conflict UI depend on R3/R4 and must continue to be labeled prototype-only until real endpoints exist.

## Execution sequence after separate implementation authorization

1. **R5 local initialization:** complete; preserve the current local source of truth. Any initial commit remains owner-controlled and is not part of this sequence unless separately authorized.
2. **Resolve OD-R2 details.** Select the exact supported PostgreSQL 17 minor, image digest and platform for verification with the Boot candidate.
3. **Baseline:** if the owner separately authorizes an initial commit and clean clone, record tools and digests and run the baseline there. Until then, label checks as local-workspace verification, not clean-checkout verification.
4. **Verify OD-R2 in isolation.** Test the Boot candidate and exact PostgreSQL image together, including fresh and existing-volume runs and live browser checks. Adopt Boot only after compatibility passes. Keep literal clean-checkout verification separate from the candidate run if no commit exists.
5. **Apply OD-R1** in isolated Compose and meet each Mailpit acceptance criterion. This can run concurrently with step 4 if it does not conflict with the Compose edit.
6. **Finalize and review R3 contracts** against PRD/SPEC before implementing typed boundaries or studio workflows. Specify unsupported versions, historical access without silent upgrades or derivation substitution, and explicit unavailable responses.
7. **Finalize and review R4 contracts** using the R3 field definitions. Require approved per-studio golden vectors and specified tests before implementing the canonicalizer.
8. **Implement T04**: additive Flyway migration, typed mappings/repositories, owner-scoped transactional compare-and-append; run PostgreSQL ownership, rollback, concurrency and fingerprint suite.
9. **Complete supported T05 client boundary** using approved R3/R4 contracts; add API mapping, compatibility/error and conflict behavior tests. Preserve prototype-only interactions for endpoints not implemented.
10. **Clean-checkout closeout:** only after a separately owner-approved commit exists, rerun clean install/build/tests, Compose fresh start/migration, live API/browser verification, document actual results, update task statuses. Keep T02–T05 in progress until each criterion is evidenced.
11. Stop for owner review. At the time of the 2026-12-04 closeout, this sequence did not authorize T06+ studio/security feasibility work or production studio implementation. The later 2026-12-06 owner decision separately authorizes only disposable T08–T10 software feasibility tooling; it does not authorize physical work or production studio implementation. See [the recorded scope decision](OWNER_DECISIONS_REQUIRED.md#separate-scope-decision-t08t10-disposable-feasibility-prototypes).

## Owner responses and detail review

Verify the [read, replay and recovery protocol](OD_R3_OD_R4_READ_REPLAY_RECOVERY_CORRECTIONS.md) in the next independent review before OR-08. Add decoder compatibility, guarded admission and trusted-clock commit fencing to the future proof sequence. No owner state changes.

Review the [6.18 proposal and verification prerequisites](OD_R3_OD_R4_FINAL_TARGETED_CORRECTIONS.md#owner-decisions-and-remaining-gates) before final detailed approval. Keep the admission cutoff, retained-resource rules and error oracle separate from measured policy choices and implementation evidence.

Review the [targeted corrections](OD_R3_OD_R4_TARGETED_CORRECTIONS.md) and rerun the independent documentation review before OR-08. OR-01–OR-07 remain pending or conditional as listed in the [owner package](OWNER_REVIEW_PACKAGE_OD_R3_OD_R4.md). Sequence PostgreSQL barriers for receipts/pins and restart fence verification before affected paths activate. OR-09 remains separate and Phase 7 is unauthorized.

Use the [recorded approvals](OWNER_DECISIONS_REQUIRED.md#owner-approvals--2026-12-03) and their remaining implementation prerequisites. OD-R5 local initialization is complete. Any initial commit remains owner-controlled.

OD-R1–OD-R4 direction approval leaves all implementation gates in place. Any change to V1 scope, studio priority, or acceptance criteria requires a separate explicit product decision.

## Delegated OR decisions — 2026-12-04

OR-01–OR-05 are resolved at policy/design level under `DELEGATED_DECISION_RECORD_2026-12-04.md`. Their implementation steps remain mandatory, including owner-scoped recovery persistence, exact canonicalization and rejection tests, database clock-watermark evidence, cursor encryption/key lifecycle, and OR-07 tuple/workload evidence. OR-06 remains conditional on legacy preflight results. OR-07 evidence and OR-08 independent detailed-contract review remain open. OR-09 remains not authorized. This addendum does not mark implementation steps complete.
