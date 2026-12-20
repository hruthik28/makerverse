# Release readiness

**Decision — BLOCKED.** Deployment preparation is available for review. No production deployment, merge, infrastructure purchase or release has been authorized.

## Preparation checklist

| Check | Status |
| --- | --- |
| Production image and frontend/backend builds | Local verification recorded below |
| CI, candidate publication and protected deployment workflows | Prepared locally; hosted CI result pending |
| PostgreSQL migration and role checks | Disposable verification recorded below |
| Production configuration and secrets | Validation prepared; target secret references unverified |
| DNS, TLS, ingress and private networking | Pending provider and target approval |
| Authentication, ownership, studio persistence and exports | Local test scope only; target acceptance pending |
| Backup and rollback | Procedures documented; target restore and rollback exercise pending |
| Monitoring and on-call | Alert proposal documented; target integration and owner pending |
| Release authority | Pending explicit owner approval |

## Required before release

- [ ] Approve provider, region, budget, domain, data retention, operator, and recovery objectives.
- [ ] Close the applicable gates in [Release criteria](RELEASE_CRITERIA.md) and [remaining target evidence](V1_REMAINING_AUTHORIZATION_AND_TARGET_EVIDENCE.md). Preserve the separate Paper activation and shared workflow gates.
- [ ] Review current dependency and image scan findings, security and privacy controls, and accessibility evidence.
- [ ] Obtain a green hosted CI run for the exact candidate and record its immutable digest.
- [ ] Verify protected environments, secret references, DNS, TLS, trusted ingress, database privileges and mail delivery.
- [ ] Rehearse migration and recovery in isolation, verify backup integrity, and record rollback compatibility and measured objectives.
- [ ] Approve the specific artifact, environment, scope and deployment window.
- [ ] After authorized deployment, complete [production smoke testing](PRODUCTION_SMOKE_TEST.md) and monitor for at least 15 minutes.
- [ ] Record the owner release decision and remove the temporary deployment authorization.

## Evidence

Local frontend unit tests and build passed. Maven verification completed with 305 tests reported, 88 skipped because PostgreSQL-dependent environments were absent on the host. The disposable database and packaged browser result is recorded in [Project status](PROJECT_STATUS.md). Hosted [CI run 4](https://github.com/hruthik28/makerverse/actions/runs/50614333834) passed frontend, backend, packaged PostgreSQL and Playwright checks, and the image scan. Optional GitHub dependency review was skipped because the dependency graph is disabled. The documentation-only follow-up commit requires a fresh CI run.

The [historical gate report](V1_FINAL_21_GATE_CLOSURE_REPORT.md) covers an earlier source state. It does not establish production acceptance. Current application defaults still expose sample workspaces and keep studio activation gated.
