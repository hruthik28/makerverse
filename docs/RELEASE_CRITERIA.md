# MAKERVERSE Release Criteria

## Current V1 scope

The latest owner decision includes Book, Brick, Paper, Shared Assistance and
Shared Workflow. Historical Book/Brick-only scope and exclusions are superseded.
Use the version 3 registry and its source-bound evidence for current decisions.
Paper history retains the original unestablished custody finding. Scope approval
does not establish implementation, security, capacity or deployment readiness.
Production remains NO_GO until all applicable technical and target gates pass.

## Current AI-only assessment

The [AI-only reassessment](AI_ONLY_ACCEPTANCE_REASSESSMENT.md) identifies local software evidence and the remaining environment and product decisions. The [final matrix](V1_AI_ONLY_FINAL_COMPLETION_MATRIX.md) records the revised dispositions. Release remains blocked until applicable evidence and explicit production authorization are available. Paper activation requires its own bounded authorization after OD-PAPER-05.

## Automated release preflight

The [release evaluator](RELEASE_PREFLIGHT.md) checks the [V1 registry](V1_ACCEPTANCE_REQUIREMENTS_TRACEABILITY.md) and fails closed on missing target evidence, owner decisions or separate release authorization. Local PASS establishes only the tested local scope. Production deployment and Paper runtime activation remain separately gated.


## Current AI-only verification note — 2026-12-10

The owner-approved AI-only V1 acceptance amendment dated 2026-12-10 replaces participant observation with documented AI-assisted analytical evaluation, synthetic scenarios, automated usability/accessibility checks, and reproducible software verification. It does not waive security, privacy, accessibility, integrity, operational readiness, or physical-claim limits. Current prototype evidence includes three repeated 43/43 T08–T10 runs, 3/3 frontend unit tests, build PASS, immutable UI-only Playwright 7/7, and 38 axe scans; these do not establish production studio behavior, physical performance, real-user usability, release suitability, or WCAG certification. Current host Maven had two PostgreSQL-gated skips; Milestone 6.46 remains the latest successful live PostgreSQL-backed foundation evidence. Full release remains NOT READY.

## Current runtime evidence — Milestone 6.46 (2026-12-05)

The infrastructure-dependent foundation checks now have PASS evidence: backend image build; PostgreSQL 17.12 fresh and V1-upgrade migration paths; schema/constraint/index/FK and PUBLIC/runtime-role privilege assertions; 13/13 PostgreSQL test-profile tests; and live PostgreSQL-backed Playwright 6/6. Host Maven was 11 passed with two DB-gated skips, both separately run in Compose. Frontend unit/build passed. This does not pass release readiness: production auth/project/recovery/cursor/studio behavior, internal OR-08 evidence and findings disposition, physical-claim limitations, full V1 visual-reference coverage (only seven captures in MVR-VIS-01 v1.0 have limited owner approval), and owner authorization remain open. Participant observation is no longer a V1 prerequisite under the 2026-12-10 owner decision. See [Milestone 6.46](MILESTONE_6_46_POSTGRESQL_AND_END_TO_END_VERIFICATION.md).

The T08–T10 software prototypes and their local automated tests/repeatability artifacts are recorded in [FEASIBILITY_RESULTS.md](FEASIBILITY_RESULTS.md). They provide bounded digital evidence only and do not satisfy production-scope release acceptance or all digital F-01–F-03 criteria. No physical performance, actual-user outcome, independent human reference, or owner approval is inferred from them.

**Status:** Proposed release gates for owner review. No release is approved or claimed.

**Earlier verification update (2026-12-05; superseded by Milestone 6.46):** frontend/build passed; Docker was unavailable and E2E stopped before Playwright. The later isolated runtime evidence is recorded at the top of this document. No release or Phase 7 authorization is implied.

## Release definitions

| Milestone | Audience | Studio coverage | What it proves | What it does not claim |
|---|---|---|---|---|
| Internal feasibility package (65–85 hours) | Developer and invited reviewers only | Experimental Paper, Book, and Brick prototypes are each represented | Whether the highest-risk algorithms, exports, build path, and security integration merit further work | Not a product MVP, not hosted, not full V1, and not acceptance of the three studios |
| Target V1 release (provisional 250–375 focused hours plus external gates) | Intended users after evidence and operational readiness | Complete approved Paper, Book, and Brick scope | The PRD/SPEC acceptance workflows work end to end on the supported desktop/tablet environment | No engineering-safety, universal compatibility, formal accessibility certification, or ASVS certification claim |
| Stretch after V1 | Only after separate approval | Future studios or enhancements outside approved V1 | Approved post-V1 roadmap items | No stretch item substitutes for a V1 acceptance requirement |

## Internal feasibility package gates

The internal package may be shared only as an experimental prototype when all of these conditions hold:

- Local build and service instructions work from a clean checkout.
- Paper, Book, and Brick each have a separate prototype path. A missing or failing path is reported directly.
- Deterministic tests and separately derived specification-based expected values/invariants accompany each generated result; do not describe internal AI calculations as independent human references.
- Paper fixtures cover all four approved families at least once. The report states whether the additional cases, print and physical gates were completed.
- Book fixtures show both Saddle-stitch and Pamphlet-stitch as separate paths, with page boundaries and unresolved assumptions visible.
- Brick fixtures distinguish required quantities, known inventory, and unknown inventory. Real-part fit, availability, and audience value remain unverified and must not be claimed.
- Generated files are labeled experimental. No partial output is described as a successful export.
- No production user data, real credentials, production secrets, or public service is used.
- The report lists failures, missing tests, open owner decisions, and the next full-V1 estimate.

This package is not releasable to users. It does not satisfy registration, verified authentication, project persistence across devices, full dashboard, complete editors, full demonstrations, complete exports, tablet workflows, or V1 acceptance. All tasks in this phase are planning, feasibility, or disposable prototype/readiness work; none authorizes production implementation. Production work requires applicable digital-feasibility and security/privacy/accessibility gates, a reviewed full-V1 estimate, and separate explicit Phase 7 authorization. Physical performance remains unverified and must be disclosed/restricted in any later V1 claim.

## Target V1 release gates

### Product and studio behavior

- **Paper:** The complete digital workflow supports Cuboid, Triangular Prism, Square Pyramid, and Cube. For each, mathematical geometry, connected net, tabs, cut/fold mapping, estimates, instructions, validation, PDF/SVG structure, sheet dimensions, examples, boundaries, invalid inputs, and repeated outputs pass deterministic tests. Multi-sheet SVG is a ZIP with one SVG per sheet and the approved manifest. No claim of physically verified scale, fold, fit, or assembly is made unless physically tested; otherwise disclose/restrict those claims.
- **Book:** The complete digital workflow supports A5, A6, and approved custom-size workflows with page counts 8–64 in multiples of four. Page/leaf/sheet/signature/imposition/blank-page/material/cover-spine results match separately derived formulas and fixed expected cases. Saddle-stitch and pamphlet-stitch remain distinct. Both examples, bindings, boundaries, invalid inputs, file structures, and repeated outputs pass. Physical printing and binding performance remain unverified until tested and must be disclosed/restricted.
- **Brick:** The complete digital workflow supports catalogue, placement, move/rotation/stack/removal, grid, validation, inventory, stages, examples, and PDF/CSV outputs. Synthetic catalogue fixtures must check schema, dimensions, rotation, connectivity/collision, disconnected states, quantity aggregation, unknown-versus-zero inventory, stage mapping, boundaries, invalid inputs, file integrity, and repeatability. Do not claim real-part availability, physical fit/build, audience value, or commercial compatibility without evidence.
- **Shared assistance:** Every studio supports template browsing and bounded deterministic suggestions. Users confirm suggestions and all required inputs. Ambiguous and unsupported requests receive clear guidance.
- **Shared project flow:** Users register, verify email, sign in, create, save, reopen across devices, edit, rename, delete after explicit confirmation, and export. Save status distinguishes authoritative commit, proven noncommit and Outcome unknown. Verify original-ID recovery and safe retry under the [save recovery flow](UX_FLOWS.md#save-validation-and-concurrency-recovery). Invalid but representable drafts save separately from validation/export eligibility.
- **Conflict handling:** Immutable revisions and optimistic concurrency prevent silent overwrites. The user can reload the latest revision or preserve the local draft as a separate copy. No automatic merge exists. Current saved revision always reopens with editable inputs. Verify decoder rollout/recovery and resource-independent saved-input reads as defined in the [data model](DATA_MODEL.md#current-head-decoder-compatibility-and-recovery).
- **Retention and deletion:** Revision age/count policy is up to 365 days and at most 100 revisions, whichever is reached first; cleanup is daily; current revision and exact pinned resources are preserved. Project content deletion is permanent. The owner-scoped content-free receipt may remain for 30 days after deletion. Account and backup deletion policies are separately documented before production.

### Platform, security, and accessibility

- Frontend uses React/TypeScript/Vite; backend uses Java 21/Spring Boot modular monolith and REST; PostgreSQL/Flyway/Spring JDBC; Docker. No unapproved stack substitution.
- Backend calculations, validation, instructions, and export generation are authoritative and deterministic. Ordinary viewport interactions stay local.
- Owner isolation is tested on every project/revision/export route; database runtime credentials have least privilege; no Supabase or RLS is introduced.
- Registration has uniform `202`, verification before session creation, 24-hour verification token, seven-day automatic pending-account cleanup, and rate-limited resend.
- Passwords follow the approved Unicode/byte bounds without trimming, normalization, or truncation. Argon2id meets at least 19 MiB / 2 / 1; provider and higher cost are deployment-benchmarked.
- Session policy enforces 60-minute idle and 24-hour absolute expiry, cross-device sessions, cryptographically secure 256-bit session/CSRF tokens, 30-minute pre-auth/reset tokens, single-use reset, CSRF, exact Origin checks, logout, and revocation.
- Export generation is synchronous only if the approved feasibility gate passes. Otherwise stop and seek approval for the smallest evidence-based architectural change.
- API request, pagination, placement, and export candidates have been evaluated against the full synthetic acceptance matrix for Paper, Book, and Brick. Raise restrictive candidates. The exact candidate numbers are not approved production limits until workload evidence supports them.
- Apply ASVS 5.0.0 Level 1 across the application and targeted Level 2 checks for authentication, sessions, access control, cryptography, and APIs. Record evidence; make no certification/compliance claim absent verification.
- Meet core keyboard, screen-reader, contrast, semantic-label, structured-alternative, and tablet workflow criteria. WCAG 2.2 AA remains a target, not a claim without evaluation.
- Record AI-assisted accessibility analysis and automated axe, keyboard-only, focus, semantic/accessibility-tree, contrast, and responsive checks against the release candidate. Do not claim a human screen-reader evaluation, independent accessibility review, or WCAG conformance certification unless that evidence exists; unresolved accessibility gaps block or restrict release claims.

### Verification evidence

Require real evidence for serialized first-use watermark initialization, non-regressing receipt/read/cleanup classification, uncertain-write reconciliation, supported primary-promotion durability, durable clock fencing, mixed dependency order and browser recovery before declaring those paths ready. Require application-visible proof before displaying **Save failed**; harness-only rollback knowledge is insufficient. [Clock/read/recovery acceptance cases](OD_R3_OD_R4_CLOCK_READ_RECOVERY_FINAL_CORRECTIONS.md#acceptance-cases-specified-not-executed).

Copy release checks use the canonical `POST /projects/{projectId}/copies` route, where `{projectId}` is the authorized source and the response identifies the newly created destination. If owner recovery discovery is approved, release verification must prove a durable owner-scoped intent exists before mutation dispatch, outcomes reconcile after receipt expiry without browser context, foreign-owner discovery is masked, terminal retention meets the delegated minimum interval, and missing evidence remains **Outcome unknown**. Verify `recent` boundary/equality under trusted database E and its approved horizon; clock distrust must fail closed. Reservation replay, business-result replay, intent state, and attempt outcome remain separate. Every recovery response satisfies the complete `MutationRecoveryItem` union schema with `identity.kind` as the kind discriminator. Intent states are PREPARED, IN_PROGRESS, OUTCOME_UNKNOWN,  COMMITTED and CLOSED_NOT_COMMITTED; attempt NOT_COMMITTED is immutable attempt evidence only. Duplicate delivery in IN_PROGRESS or OUTCOME_UNKNOWN cannot create another attempt. Until the API/data contract is reviewed and implemented, do not claim fresh-session recovery support. See the [expanded archive/recovery acceptance matrix](OD_R3_OD_R4_ARCHIVE_RESPONSE_RECOVERY_TARGETED_CORRECTIONS.md#acceptance-case-matrix), specifying 94 documentation-defined, unexecuted cases, including conditional CPY-10 and CPY-11/12 recovery branches.

- JUnit domain/contract/security/persistence tests and frontend unit tests pass.
- Playwright exercises real packaged same-origin flows for registration/verification, login, project ownership, all three studios, save/reopen, conflict recovery, tablet workflows, and export contents/headers.
- PostgreSQL migrations run from clean and supported prior schema; runtime DDL access is denied.
- Digital page/sheet completeness, output dimensions, algorithms, and file integrity have measured test evidence. Physical scale, printing, folding, binding, fit, and building are explicitly marked unverified unless separate physical test evidence exists; no such experiments are authorized by the AI-only acceptance decision.
- Docker image, trusted-proxy/TLS configuration, secrets, mail delivery, backup/restore, monitoring, cleanup, and resource budgets have production owners and evidence.
- Security logs omit credentials and project contents; errors reveal no stack/SQL details; dependency/license review and SBOM are recorded.
- Before authentication is implemented, the applied PostgreSQL migration must enforce registration-status/verification-timestamp consistency and the runtime role must be verified to lack database CREATE/TEMP and schema CREATE privileges while retaining only required access. Static migration review is not database verification.
- Historical environment evidence (2026-12-04; superseded by Milestone 6.46): the guarded PostgreSQL test was skipped and Playwright did not launch because Docker Desktop was unavailable. See [Milestone 6.43](MILESTONE_6_43_POSTGRESQL_RUNTIME_VERIFICATION_AND_GATE_EVIDENCE.md).
- Historical rerun (2026-12-05; superseded by Milestone 6.46): Docker server pipes were unavailable, PostgreSQL was not reachable, and Playwright did not launch. See [Milestone 6.44](MILESTONE_6_44_POSTGRESQL_AND_END_TO_END_VERIFICATION.md).
- **Participant validation is not a V1 prerequisite under the owner-approved 2026-12-10 AI-only acceptance decision.** The former participant protocols are historical/inactive. Require the replacement AI-assisted analytical scenario record and software evidence defined in [Differentiation Hypotheses](DIFFERENTIATION_HYPOTHESES.md#active-v1-ai-assisted-analytical-evaluation). Do not describe synthetic scenarios as user outcomes, preference, product fit, or market validation.

## Blocking conditions

Feasibility/readiness completion is distinct from V1 release readiness. Passing the internal package gates authorizes only a review and re-estimate. V1 release remains blocked until every target gate below has evidence, all three studios meet the amended digital acceptance criteria, AI-assisted scenario evidence and reproducible software verification pass, production security/privacy/accessibility/operations are resolved, physical-dependent claims are appropriately restricted/disclosed, and the owner explicitly approves release readiness. No 28-day task is production implementation authorization.

Do not release V1 if a required studio or acceptance workflow is missing, a calculation is nondeterministic, generated-file integrity or stated digital dimensions are wrong, ownership isolation fails, save conflicts lose a version, required session/CSRF controls fail, an export is partial, a required software/security/accessibility/operational criterion remains unresolved, or unverified physical behavior is presented as verified. Record and review failures; do not relabel them stretch.

Do not treat the internal package as a reduced public release. Any proposed user-facing reduction requires explicit owner approval and updated PRD, SPEC, PRODUCT_DECISIONS, and acceptance matrix. See [Implementation Plan](IMPLEMENTATION_PLAN.md) for consequences of schedule-driven reductions.

Recovery acceptance inputs are defined in [RECOVERY_ACCEPTANCE_FIXTURES.md](RECOVERY_ACCEPTANCE_FIXTURES.md). The current matrix contains 95 documentation-defined, unexecuted cases, including FLT-10 for concrete project-resource binding. CPY-10 is hypothetical only; ArchiveOnly-source copy stays disabled until required destination tuples are supported by feasibility evidence and capability activation is verified. Deterministic test-only cursor vectors do not define production cryptography or key verification; production cursor activation remains gated on OR-05 implementation/security evidence. Live acceptance tests must use the actual returned cursor. These documents do not satisfy runtime or release evidence. FLT-10 requires same-owner cross-project reuse to return `400 VALIDATION_FAILED` at `/cursor` only after ordinary authorization of the requested project.

**Historical verification status (2026-12-05; superseded by Milestone 6.46):** Maven `verify` completed with 8 passed and the PostgreSQL integration test skipped; frontend unit tests (3/3) and build passed. Docker was unavailable, and Playwright did not start. The [current eligibility assessment](PHASE_7_ELIGIBILITY_READINESS_ASSESSMENT.md) remains authoritative: Phase 7 is NOT READY and unauthorized.
### Historical readiness evidence note — 2026-12-05 (superseded by Milestone 6.46)

The current local verification rerun does not satisfy PostgreSQL, migration, backend/API, Playwright, or runtime-security release criteria: the Docker engine pipe is unavailable and the browser runner exits before Playwright. Frontend unit/build checks pass; the last complete Maven run skipped its guarded PostgreSQL integration test. Static review and Compose parsing are not substitutes for service execution, database ACL evidence, production-security review, or release acceptance. See [Milestone 6.44](MILESTONE_6_44_POSTGRESQL_AND_END_TO_END_VERIFICATION.md) and [current Phase 7 assessment](PHASE_7_ELIGIBILITY_READINESS_ASSESSMENT.md). Phase 7 remains NOT READY and unauthorized.

### Runtime recheck — 2026-12-05 (superseded by Milestone 6.46)

Docker Desktop remains unusable: the latest read-only engine `/info` check returned HTTP 500; an earlier check from the sandbox reported named-pipe access denied. Prior backend logs reported no route to the Linux VM. The isolated Compose suite stopped before database startup/health, migrations, backend tests or Playwright. Latest Maven run: 13 tests, 11 passed, 0 failed, 2 PostgreSQL-dependent skips. Frontend unit/build and E2E safety checks pass; the guarded E2E runner stopped before Playwright. Actual image, PostgreSQL, effective ACL, backend integration, browser and accessibility checks remain not run. This does not satisfy any runtime release criterion. See [Milestone 6.45](MILESTONE_6_45_POSTGRESQL_RUNTIME_RECHECK.md). Phase 7 remains NOT READY and unauthorized.
