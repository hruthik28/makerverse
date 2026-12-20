# Authoritative Remaining Readiness Execution Plan

**Scope note:** This plan governs the separate Phase 7 eligibility/readiness gate. It is not the execution plan for Phase 4 / Milestone 7 / Step 7.1 backend, database, and authentication work. OR-09 remains `Not authorized` for Phase 7; under the current owner-selected hierarchy it is not a Step 7.1 entry condition. See [`TASK_BREAKDOWN.md`](TASK_BREAKDOWN.md#step-71-sequence) for the Step 7.1 sequence.

## Current mobilization handoff

The consolidated dependency-aware gate register now lives in [PHASE_7_MOBILIZATION_PLAN.md](PHASE_7_MOBILIZATION_PLAN.md). The [Phase 7 eligibility assessment](PHASE_7_ELIGIBILITY_READINESS_ASSESSMENT.md) remains the current verdict. The owner-approved AI-only V1 acceptance model dated 2026-12-10 removes participant observation as a V1 acceptance prerequisite; synthetic/AI evidence must not be represented as human evidence. Physical experiments remain unauthorized, and physical-dependent claims are limited as documented in the owner decision. No Phase 7 work, OR-08 disposition, production studio implementation, physical experiment, or participant session is started or authorized by this pointer.

## Runtime blocker closure — Milestone 6.46 (2026-12-05)

The Docker engine was subsequently started by the owner and verified reachable. Backend image build passed; isolated PostgreSQL 17.12 fresh V1–V3 migration, repeat validation, disposable V1 upgrade, database schema/ACL assertions, and all 13 PostgreSQL profile tests passed. Live PostgreSQL-backed Playwright passed 6/6. Host Maven was 13 total / 11 passed / 0 failed / 2 PostgreSQL-gated skips, with both DB tests separately executed successfully in Compose. Frontend unit/build passed. See [Milestone 6.46](MILESTONE_6_46_POSTGRESQL_AND_END_TO_END_VERIFICATION.md).

This closes the prior local infrastructure blocker for implemented behavior only. Production feature implementation, internal OR-08 review, physical performance evidence, complete V1 visual-reference coverage (only seven captures are approved), release, and OR-09 authorization remain open. Participant observation is no longer a V1 acceptance prerequisite. Phase 7 remains NOT READY.

**Prepared:** 2026-12-04  
**Purpose:** Repository-grounded dependency plan for the delegated readiness work.  
**Status:** Inventory established; execution in progress. This plan does not claim that readiness gates have passed.

## Authority and method

This plan follows `AGENTS.md`, the PRD/specification, accepted architecture and owner-decision records, current API/data/security contracts, implementation/task plans, feasibility evidence requirements, test strategy, release criteria, and the user's delegated instruction dated 2026-12-04. Where repository documents conflict, the governing approved requirement takes precedence and the conflict is recorded for resolution. No approval, measurement, user feedback, physical result, or test result is inferred.

The repository has no Git commit/history, so file authorship and historical revisions cannot be authenticated from Git. The current working tree is the source of truth. No file is staged, committed, pushed, or associated with a remote.

## Current-state baseline

| Area | Observed state | Consequence |
|---|---|---|
| Scope and schedule | Full Paper → Book → Brick V1 scope; 28 calendar days / 65–85 hours is the feasibility/readiness baseline. Full-V1 250–375 hours is still provisional (`IMPLEMENTATION_READINESS.md`, `IMPLEMENTATION_PLAN.md`). | Preserve the baseline and all studios; re-estimate only from evidence. |
| Runtime | Milestone 6.46 verified Java 21/Maven foundation checks, PostgreSQL 17.12 Compose integration, migrations, privileges, frontend, and live PostgreSQL-backed Playwright. See [Milestone 6.46](MILESTONE_6_46_POSTGRESQL_AND_END_TO_END_VERIFICATION.md). T08–T10 use Java 21/Maven in a separate local tool workspace; see [feasibility results](FEASIBILITY_RESULTS.md). | Runtime evidence applies to the foundation and bounded prototypes only; no production studio runtime exists. |
| Infrastructure | Milestone 6.46 resolved the previous Docker engine blocker for the implemented foundation and ran isolated test resources. Existing project volumes were preserved. | Do not repeat destructive or broad cleanup. The feasibility CLI prototypes do not require Docker or database services. |
| Backend | Health/error/request-validation and Flyway V1 foundation exist. No auth, project repositories/API, recovery, studio configuration persistence, algorithms, instructions, or exports (`backend/`, `IMPLEMENTATION_READINESS.md`). | Foundation checks can be repeated; application features must follow contracts and gates. |
| Frontend | React/TypeScript/Vite prototype with real health client; project/studio flows remain illustrative/local-only (`frontend/`, `PROJECT_STATUS.md`). | Preserve it as a visual/layout reference; do not misrepresent it as production behavior or rebuild it. |
| OD-R3/OD-R4 | Latest recorded correction is Milestone 6.39. No Milestone 6.40 report is present in `docs/`. The current cursor correction adds concrete resource binding and FLT-10; independent re-audit remains required (`PROJECT_STATUS.md`, cursor correction/audit reports). | Review current contracts directly, resolve delegated policy decisions where supportable, then obtain fresh independent review. |
| Acceptance/docs | Recovery/cursor acceptance documentation is not implementation evidence. The current status report records 95 cases, 14 cursor fixtures, 41 original mappings. | Independently verify current files and hashes before relying on counts; tests are still required for implemented behavior. |
| Owner decisions | OR-01–OR-05 policy decisions are recorded as resolved under delegation; OR-06 remains Conditional, OR-07 Pending evidence, OR-08 internal AI-assisted review incomplete, and OR-09 Not authorized. The 2026-12-10 AI-only acceptance amendment is separately recorded and does not change OR states. | Preserve evidence-dependent gates, physical authorization, owner visual disposition, and release authorization. |
| Feasibility | T08–T10 bounded software prototypes, automated tests, AI-assisted oracles, synthetic fixtures, and repeatable artifacts are recorded in [FEASIBILITY_RESULTS.md](FEASIBILITY_RESULTS.md). These support digital criteria only; physical performance, Brick real-catalogue provenance, and production limits remain unverified. | Continue digital acceptance verification in Paper → Book → Brick; restrict physical-dependent claims absent physical evidence. Participant observation is not a V1 acceptance prerequisite. |
| Git | `master`, no commit, empty index, no remote; all project files are untracked. | Do not stage or create history. “Clean checkout” cannot be claimed. |

## Dependency-ordered execution

| Order | Work package | Dependencies and acceptance evidence | State |
|---|---|---|---|
| 0 | Baseline and plan | Inventory source files, docs, commands, Git/infrastructure state; establish protected artifacts and current hashes. | Complete |
| 1 | Contract and decision closure | Directly inspect OD-R3/OD-R4 and cursor/recovery contracts, fixtures and traceability; resolve every decision that delegated authority can settle; preserve evidence-dependent OR-07 and external gates. Produce a decision log and fresh independent audit; correct material findings and repeat review. | Complete at documentation level: separate reviewer individually checked all 41 primary mappings and cursor routes/fixtures; no 6.40 report exists and no missing contract correction was found. OR-01–05 choices recorded; historical hash provenance remains unresolved; OR-08 review remains a gate |
| 2 | Local verification baseline | Check JDK/Maven/Node/npm and dependencies; run unit/build commands that do not require Docker. Inspect test configuration before execution. Re-run backend suite and integration only when required services are available. | Partial: current Maven verify 12 total / 10 passed / 0 failed / 2 PG tests skipped; frontend 3/3 and build pass; E2E safety passes but actual runner blocks at Docker API 500 before Playwright. Disposable V1 upgrade test added but not executed. |
| 3 | Shared security and persistence feasibility/implementation | Complete contract prerequisites first; then implement only gates explicitly supported by approved requirements and delegation. Add migrations/repositories/auth/recovery only with coherent contracts, and prove ownership, rollback, concurrency, migration recovery and security through tests. | Pending; contract/Docker dependencies |
| 4 | Technical feasibility in priority order | Paper F-01 and applicable F-05 first; Book F-02 next; Brick F-03 last. Each requires bounded, deterministic prototypes, independent references, complete artifacts and repeatability. No studio production workflow before its feasibility and contract gates. | Blocked for unprovided inputs/physical validation; local analytical work may proceed |
| 5 | Shared capacity/security evidence | F-04 rate limits, F-05 exports, F-06 session integration, F-07 account lifecycle, F-08 durable mail outbox, with actual DB/load/target-runtime measurements and recovery evidence. | Pending; Docker/target environment dependencies |
| 6 | AI-only acceptance and visual approval | Record AI-assisted analytical scenarios, synthetic test data, automated usability/accessibility evidence, and claim limitations. Obtain owner disposition for remaining V1 visual coverage; MVR-VIS-01 v1.0 approval covers seven captures only. | AI-only acceptance model approved; evidence execution remains tied to implemented V1 surfaces. MVR-VIS-02 owner disposition pending. |
| 7 | Regression, independent reviews, estimate and handoff | Fresh reviews of contracts, implementation/persistence, security, feasibility, accessibility/user workflows, and release; resolve findings; re-estimate full V1 from measured evidence while retaining all scope. | Pending prior work |
| 8 | Final Phase 7 assessment | Evaluate every gate PASS/PARTIAL/FAIL/BLOCKED/NOT APPLICABLE with cited evidence. Phase 7 remains NOT READY unless every mandatory gate is actually met and a separate explicit OR-09/Phase 7 authorization is recorded; this delegation does not itself authorize Phase 7. Release remains a separate gate. | Not reached |

## Execution rules

- Start each work package with objective and acceptance criteria; close it with changed files, actual commands/results, decisions, evidence, and remaining blockers.
- Run no implementation tests until dependencies and test fixtures are understood. Never alter assertions to obtain a pass.
- Never delete/recreate the original database volume. Use disposable test data/volumes only.
- Keep physical printing/assembly claims limited until verified, full V1 visual coverage, and deployment-specific capacity evidence explicitly open until their required evidence exists. Participant feedback is not a V1 acceptance prerequisite under the approved AI-only model. Record the limited MVR-VIS-01 v1.0 approval as applying only to its seven captures.
- Do not implement studio algorithms or production workflows before the relevant feasibility and detailed contract gates.
- Preserve fixture files and expected digests unless a concrete defect is proven and the change is explicitly traceable.
- Keep historical audit reports immutable; current corrections and disposition belong in new/current tracking documents.

## Current blockers and next action (historical snapshot; runtime item superseded by Milestone 6.46)

1. No Milestone 6.40 document is present; review the current 6.39 source documents rather than infer missing work.
2. Docker engine management API is unhealthy despite running Desktop processes: backend log reports `no route to host` for Linux VM `192.168.65.7:2375`. This blocks image build inspection, Compose, PostgreSQL, migrations, and live browser verification. Recover the existing Desktop VM/network; do not reset/prune or touch user volumes.
3. No feasibility result file or studio artifacts exist; physical/participant gates cannot be claimed.
4. No Git history exists, so provenance/independence claims must disclose the limitation.

5. `npm run test:e2e` currently has four prototype tests pass and two fail because no backend is listening on `127.0.0.1:8080`; this is environmental and leaves live API/browser integration unverified.
6. The PostgreSQL integration test is guarded by `MAKERVERSE_TEST_DATABASE_URL` and was skipped in the local Maven run because no test database was available.

Next: preserve current documented cursor/recovery behavior, resolve only policy choices supportable under the delegation, then repeat database/live browser checks when Docker is available. Physical and participant gates remain external; no readiness declaration may bypass them.

## Milestone 6.42 execution update — 2026-12-04

The installed Docker Desktop service was not accessible to this process; an elevated start attempt returned service access denied, and both Docker engine pipes remain absent. No local PostgreSQL server/tools were found and no volume/database was touched. Independent static review identified the V1 account status/verification timestamp inconsistency and missing explicit `PUBLIC` privilege revokes; additive V2 and role bootstrap corrections plus guarded PostgreSQL regression assertions were added. Fresh `mvn -B verify` succeeded with 9 discovered, 8 passed and 1 PostgreSQL integration test skipped. Frontend unit tests passed 3/3 and build passed. `npm run test:e2e` blocked at Docker preflight; Playwright did not run. See [Milestone 6.42 evidence](MILESTONE_6_42_POSTGRESQL_INTEGRATION_AND_INDEPENDENT_REVIEW.md) for commands, actual outcomes, reviewer limits, and gate statuses. Phase 7 remains NOT READY and unauthorized.

## Milestone 6.43 recovery update — 2026-12-04

Rechecked Docker, Windows service, WSL, PostgreSQL binaries and runtime options. Docker Desktop is installed but no Desktop/backend process or engine pipe is active; Service Control Manager and WSL enumeration are denied. No PostgreSQL tools or installation were found. No further privileged attempt, install, Docker reset, or data/volume operation was made. The one user action needed is to open Docker Desktop normally from Start and wait for Engine running; if Windows denies, host admin must start the existing service. Maven succeeded (9 total, 8 passed, 1 PG integration skipped); frontend unit 3/3/build passed; E2E stopped at Docker preflight and Playwright did not run. A fresh separate post-fix static security review found no new static issue in V2, role grants, loopback binds, or exception redaction, but PG/penetration testing remains undone. Participant and visual-reference recording templates were added; no external evidence was created. Details: [Milestone 6.43](MILESTONE_6_43_POSTGRESQL_RUNTIME_VERIFICATION_AND_GATE_EVIDENCE.md). Phase 7 remains NOT READY and unauthorized.

## Milestone 6.44 runtime inventory — 2026-12-05

Fresh non-destructive checks confirmed Docker client 25.0.2 and Compose v2.24.3, but both configured server pipes are absent. Container, volume and Compose project state could not be listed; state is unknown. WSL enumeration is access denied and no local PostgreSQL binaries/services were found. No destructive action or new privileged attempt occurred. Maven remains 9 discovered/8 passed/1 skipped (PostgreSQL); frontend units 3/3 and build pass; Playwright did not launch. A separate post-fix static review completed without new finding in the reviewed 6.42 changes, but runtime evidence remains absent. See [Milestone 6.44](MILESTONE_6_44_POSTGRESQL_AND_END_TO_END_VERIFICATION.md) and [current Phase 7 assessment](PHASE_7_ELIGIBILITY_READINESS_ASSESSMENT.md). The required next local action is normal Docker Desktop startup from Start; Phase 7 stays NOT READY and unauthorized.

### Verification recheck — 2026-12-05

Frontend unit tests and build passed again (3/3 and successful build); standard `mvn -B verify` completed outside the sandbox with 9 tests, 8 passed, 0 failed and the guarded PostgreSQL integration test skipped. Targeted Maven `RequestValidationApiTest` passed 3/3. A diagnostic no-fork full run stalled on Java dynamic attachment and was stopped; it is superseded by the successful standard full run. Current E2E stopped at Docker preflight and did not launch Playwright. These outcomes do not satisfy PostgreSQL, migration, or live browser gates. See the [updated Milestone 6.44 record](MILESTONE_6_44_POSTGRESQL_AND_END_TO_END_VERIFICATION.md).
# Current execution update — 2026-12-05

The latest local verification confirms Maven 11 total / 10 passed / 0 failed / 1 PostgreSQL integration skipped; frontend unit 3/3 and production build pass. Compose file parsing and E2E safety helper checks pass. Docker engine is still unavailable at the expected local pipe, so fresh/upgrade migrations, effective grants, PostgreSQL integration, backend/API integration, and Playwright have not run. Separate narrow static reviewers found and then rechecked source corrections for role-secret arguments, backend/frontend build-context allowlists, JSON Pointer paths, SQL constraint assertions, transaction reconciliation, and E2E cleanup. Git history cannot authenticate reviewer provenance. Continue non-destructive work only; request the user to start installed Docker Desktop normally as the single infrastructure unblock. Phase 7 remains NOT READY and unauthorized.

