# Independent Security Review Handoff

**Status:** Prepared for assignment; no independent review has been completed or passed. This package does not authorize OR-08, Phase 7, production studio implementation, or release.

## 1. Purpose and review boundary

Commission a qualified reviewer to assess the implemented MAKERVERSE foundation and its governing security contracts, identify exploitable defects and material gaps, and return evidence-backed findings. The review must distinguish controls present in code from requirements that are only specified. A missing production feature is an implementation/readiness gap; it is not automatically a vulnerability in code that does not exist.

The reviewer may perform read-only source and document inspection against the supplied repository snapshot. Any runtime activity must use a separately approved, isolated test environment with synthetic data and no production credentials or data. This handoff itself authorizes no probing of external systems, physical activity, production deployment, or scope expansion.

## 2. Reviewer qualifications and independence

### Required qualifications

The reviewer should provide evidence of:

- At least three years of application-security assessment or equivalent demonstrated web/API security work.
- Practical Java/Spring and PostgreSQL security review experience, including migrations and database permissions.
- Familiarity with session, CSRF, authorization/IDOR, input validation, privacy-safe logging, and browser security.
- Experience mapping findings to OWASP ASVS 5.0.0 or an equivalent control framework. This does not authorize a compliance claim.
- Ability to preserve reproducible evidence and explain exploitability, impact, and limits.

If the proposed reviewer cannot meet a criterion, record the limitation and obtain an explicit scope decision before treating the review as satisfying any gate.

### Independence evidence

Before repository access, the reviewer must submit:

1. Legal or professional name, organization, role, and verifiable work contact.
2. Relevant qualifications and recent comparable review experience.
3. A relationship/conflict disclosure covering employment, financial interest, project contribution, authorship, prior review, and close personal relationships with the project team.
4. A list of MAKERVERSE milestones, documents, or code authored or materially edited by the reviewer. The reviewer must not have authored the implementation under review or its substantive corrections.
5. Confirmation that conclusions are their own and that compensation or project pressure does not depend on a favorable result.
6. Review environment, tools, dates, and artifact hashes.

Repository Git history has no commits and therefore cannot authenticate authorship or reviewer independence. Record independence as **externally attested, not Git-authenticated** unless a reliable independent provenance source is returned. A different role prompt or internal re-review is not independence evidence. If independence cannot be established, label the work internal review and leave the independent gate open.

## 3. Materials to provide and freeze

Create a read-only review bundle with a unique package ID. Record SHA-256 for every included file and an aggregate manifest hash. Include:

- Approved scope and decisions: `docs/PRD.md`, `docs/ARCHITECTURE.md`, `docs/decisions.md`, `docs/OWNER_DECISIONS_REQUIRED.md`, `docs/DELEGATED_DECISION_RECORD_2026-12-04.md`, and current readiness/status documents.
- Security and contracts: `docs/SECURITY_DESIGN.md`, `docs/API_SPECIFICATION.md`, `docs/DATA_MODEL.md`, `docs/UX_FLOWS.md`, `docs/RELEASE_CRITERIA.md`, and the current recovery/cursor correction and audit documents referenced by those contracts.
- Implementation: all current `backend/src/**`, `frontend/src/**`, `ops/**`, `compose.yaml`, `backend/Dockerfile`, `backend/.dockerignore`, frontend build configuration, dependency lockfiles, and relevant test configuration.
- Tests and executed evidence: backend unit/integration tests, PostgreSQL migration/privilege tests, frontend tests, Playwright tests, and `docs/MILESTONE_6_46_POSTGRESQL_AND_END_TO_END_VERIFICATION.md`.
- Existing static triage and current implementation inventory, with the reviewer asked to validate rather than adopt their conclusions.

Do not include secrets, `.env` files, real account data, production data, unredacted credentials, or private user content. Use sanitized configuration examples. Reviewer access to any local runtime must be time-bounded and use disposable synthetic records.

## 4. Current implementation boundary and prior evidence

Milestone 6.46 records the current executable baseline: PostgreSQL 17.12 fresh and upgrade migrations and privilege checks passed; Compose PostgreSQL tests 13/13 passed; host Maven ran 13 tests (11 passed, 2 PostgreSQL-gated skips, with the gated classes separately passing under Compose); frontend unit tests 3/3 passed; production build passed; live PostgreSQL-backed Playwright passed 6/6. These are project verification results, not independent security-review results.

The current application contains a Spring Boot foundation, health endpoint, request tracing, exception handling, Flyway migrations, PostgreSQL role controls, and a frontend presentation prototype. Production authentication/session endpoints, owner-scoped project/revision APIs, mutation-recovery/cursor endpoints, exports, and production Paper/Book/Brick workflows are absent. The reviewer must list each absent required control as **not implemented / not assessable in code**, not mark it secure or invent a vulnerability. Re-review is required when those production surfaces are implemented under their separate authorization gates.

Prior internal static triage reported no new concrete defect in the then-inspected platform layer; it identified the absent production surfaces and limited security coverage. That was an internal static review only. It was not an authenticated independent review, live security test, or penetration test. The reviewer must independently inspect the present source snapshot; do not treat this prior note as a conclusion.

The triage's concrete scope boundary was: implemented foundation files include `backend/src/main/java/com/makerverse/platform/api/ApiExceptionHandler.java`, `RequestTraceFilter.java`, `health/HealthController.java`, `persistence/FlywayMigrationRunner.java`, configuration, migrations V1–V3, PostgreSQL role scripts under `ops/postgres/`, and tests under `backend/src/test/`; production authentication/session, project/revision ownership APIs, recovery/cursor endpoints, and studio calculations/workflows were absent. Milestone 6.46 supplies runtime migration/privilege and integration-test evidence for the foundation, but it does not prove the absent controls or independently establish security. The reviewer should verify this inventory against the frozen checkout and record any changes.

## 5. Review modes and evidence labels

Report each activity with exactly one or more applicable evidence classes:

| Class | What it can establish | What it cannot establish alone |
|---|---|---|
| Static source/contract review | Control logic and contract consistency visible in supplied source/docs; reachable code paths by inspection | Runtime configuration, exploitability in a deployed system, or absence of all defects |
| Isolated runtime security testing | Observed behavior against the exact package/version and test environment | Production deployment safety, exhaustive coverage, or penetration-test assurance |
| Penetration testing | Findings from an agreed, bounded adversarial test against a specifically authorized target | Authorization to attack other targets; exhaustive assurance; closure of unimplemented future features |
| Automated test/security tooling | Results for the exact tool, configuration, scope and run | Human review, complete security, or a passing independent audit |

The reviewer must identify methods not performed. No external target testing is in scope. A penetration test requires separate written target, method, time-window, and safety authorization; this handoff does not provide it.

## 6. Required review scope and scenarios

Use `SEC-01` through `SEC-10` as coverage identifiers. For each, record applicability as **implemented**, **partially implemented**, **absent**, or **not applicable with rationale**; identify requirements, source paths, tests, evidence and residual risks.

| ID | Review area | Minimum scenarios and evidence |
|---|---|---|
| SEC-01 | Authentication and account lifecycle | Trace registration, verification, login, reset, logout, session expiry/rotation and account-state requirements. Current production auth is absent; inventory exact future acceptance evidence. For any implemented path, test enumeration parity and lifecycle invariants. |
| SEC-02 | Authorization and ownership | Build route/resource matrix from API contract. Inspect every implemented private query and owner predicate. Verify absent/foreign masking where implemented. Cross-project and cross-owner route tests must identify authenticated principal, resource owner, response and state effects. Mark production project APIs absent if still absent. |
| SEC-03 | Session, CSRF and Origin | Inspect cookie flags, token storage, rotation/revocation, unsafe-method CSRF and exact Origin enforcement. Verify no alternate servlet-session path. Test only implemented paths; do not infer future auth behavior. |
| SEC-04 | Input validation and output encoding | Exercise content type, malformed/unknown JSON fields, size/depth and numeric boundaries, SQL sort/filter allowlists, SVG/HTML/CSV escaping, and side-effect ordering. Capture exact status/body and database effects. Studio validation is not implemented and remains a later gate. |
| SEC-05 | Persistence, transaction, migrations and privileges | Review parameterized SQL, transaction boundaries/rollback, V1–V3 migration safety, constraints/FKs/indexes, runtime-vs-migration role grants, PUBLIC revocation, and test evidence. Compare claims with Milestone 6.46 raw results; distinguish reproduced reviewer checks from prior project tests. |
| SEC-06 | Errors, logs and correlation | Cause representative validation, persistence, migration, and unexpected exceptions. Compare client Problem Details with sanitized logs. Check SQL, stack, secret, body, token, cursor and foreign-resource disclosure; trace correlation IDs and log-injection handling. |
| SEC-07 | Secrets, configuration and supply chain | Trace environment/secret flow, repository exclusions, Docker build contexts/allowlists, base images, pinned dependencies, dependency advisories/licenses, build artifacts, runtime user and SBOM/release requirements. Do not print secret values in report. |
| SEC-08 | Cursor and recovery security | Review normative cursor concrete-resource integrity binding, owner/resource authorization order, malformed/tampered/wrong-scope handling, replay/expiry and public DTO disclosure. Production endpoints and production cryptographic activation are absent/open; contract review is not implementation evidence. |
| SEC-09 | Browser and deployment controls | Inspect same-origin assumptions, CSP/security headers, CORS, cookies, TLS/proxy trust and loopback-only development service bindings. Separate local Compose facts from any unconfigured production deployment. |
| SEC-10 | Abuse and resource exhaustion | Review current bounded input and rate-limit controls; identify absent paths. Propose load/abuse tests only for a separately authorized isolated target and approved limits. OR-07-dependent caps remain unresolved; do not invent thresholds. |

Cross-cutting checks: threat model completeness; data classification and minimization; trust boundaries; authentication-vs-authorization distinction; race/concurrency behavior; migration and rollback safety; denial-of-service bounds; dependency/container risk; operational assumptions; and control-to-test traceability. Review all applicable requirements in `SECURITY_DESIGN.md`; do not silently narrow scope to the table.

## 7. Finding format and severity

Use one finding per independently remediable issue. Assign stable IDs `ISR-###`. Severity must include both a qualitative level and rationale:

- **Critical:** practical unauthenticated or broadly exploitable compromise with severe confidentiality, integrity, or availability impact; urgent containment required.
- **High:** significant cross-owner/data, credential, privilege, or integrity compromise with a credible attack path.
- **Medium:** material security weakness requiring meaningful pre-release remediation, with constrained exploitability or impact.
- **Low:** limited-impact weakness or defense-in-depth gap with a specific abuse path.
- **Informational:** observation, design gap, hardening recommendation, or absent feature without a demonstrated current vulnerability.

Severity is not a substitute for impact/exploitability evidence. If using CVSS, provide version, vector, rationale, and note that project severity/disposition remains separately assessed. Avoid calling an absent feature a vulnerability unless an implemented path violates a current security requirement.

Every finding must contain:

| Field | Required content |
|---|---|
| Finding ID / title / severity | Stable ID, concise title, level and rationale |
| Status and evidence class | Reproducible / code-confirmed / suspected / not reproduced; static/runtime/pen test/tool |
| Affected requirement and component | Document section/control ID, exact file and line/function/route or artifact hash |
| Preconditions and attack path | Actor, privileges, input, sequence and relevant environment |
| Evidence | Minimal reproducible steps, sanitized request/response/log/test output; no secrets or third-party data |
| Impact and likelihood | Affected data/users/assets, confidentiality/integrity/availability, assumptions and exploitability |
| Recommendation | Concrete correction and acceptance evidence expected |
| Regression test | Unit/integration/runtime case and invariant to assert |
| Owner disposition | Open / accepted risk / deferred / fixed pending retest; decision owner, rationale, conditions and date |
| Retest | Exact fixed revision/hash, independent retest steps and result; unresolved if absent |

Do not self-close a high/critical finding solely from an author assertion. A disposition never changes owner decisions without an explicit authoritative record.

## 8. Review workflow and stop conditions

1. Project owner or delegated coordinator freezes and hashes the bundle, grants read-only access, and provides sanitized environment details.
2. Reviewer returns qualifications, conflict/independence statement, scope acceptance, modes, and limitations before inspection.
3. Reviewer records a threat model and implementation inventory, then maps all SEC-01–SEC-10 and applicable ASVS controls to code, tests, absent surfaces, or gaps.
4. Reviewer submits findings and evidence. Project team records each disposition without altering the reviewer’s original report.
5. For fixes, create a new source snapshot and regression evidence. Reviewer independently retests material findings and signs off only on the retested finding set and exact snapshot.
6. Preserve report, manifest, evidence, dispositions and retest as immutable versioned artifacts. Keep the original review unchanged; corrections produce a new review/retest artifact.

Stop and report **blocked** if scope or authorization is unclear, a real secret/data set is exposed, isolation cannot be confirmed, or a test could affect a non-test system. Do not broaden target access to compensate.

## 9. Reviewer report template

```text
Review ID / package ID:
Reviewer identity, organization, qualifications:
Conflicts and independence declaration:
Independence provenance and limitation (including Git-history limitation):
Reviewed revision/source and package manifest SHA-256:
Documents, code paths, configurations and tests inspected:
Review dates/timezone and tools/versions:
Evidence class(es): static / isolated runtime / penetration / automated:
Scope exclusions and unperformed checks:

Executive result: no material finding / findings present / blocked / incomplete
SEC-01..SEC-10 applicability and result:
Threat model and trust boundaries:
Finding register (ISR-### entries):
Unimplemented production requirements (separate from defects):
Residual risks and owner decisions required:
Required remediation and independent retest:
Conclusion limited to this package and review mode:
Reviewer signature/attestation and date:
```

## 10. Gate boundary and next action

This handoff is preparation only. It does not establish independent review, satisfy OR-08, approve any owner decision, or authorize implementation or release. OR-08 and Phase 7 remain in their recorded states until their governing evidence and approval requirements are met.

**Next action:** appoint a reviewer meeting Section 2; obtain the independence and conflict materials; freeze and deliver the read-only bundle; receive the scoped report and findings; then process remediation and independent retest as separate immutable artifacts. A reviewer may assess the existing foundation now, but absent production authentication/project/recovery/cursor/studio surfaces must remain explicit open implementation requirements for their later authorized review.
