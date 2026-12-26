# Release readiness

The [production closure campaign](PRODUCTION_CLOSURE_REPORT.md) added local verification and proposed security hardening. [Production remains NO_GO](PRODUCTION_READINESS_ASSESSMENT.md). Target evidence, owner decisions and separate release authorization remain outstanding.

**Decision — BLOCKED.** Preparation and CI do not authorize publication, deployment, merge or release.

| Area | Evidence and remaining work |
| --- | --- |
| Builds and tests | [CI verification report](CI_VERIFICATION_REPORT.md) records test counts, historical failures and limitations. Confirm the final hosted run in PR #1. |
| Image | Clean and cached builds, non-root runtime, local vulnerability scan and ephemeral SBOM are checked in CI. Record the approved registry digest after authorized publication. |
| Database | Disposable Flyway upgrade, failure, role, backup and cross-cluster restore checks. Target connectivity, managed recovery and compatibility require separate evidence. |
| Security | Production startup validation, origin and session boundaries, ownership tests and workflow policy checks. Review target ingress, secret custody and scan results before release. |
| Hosting | Provider, region, budget, capacity, DNS, TLS, private database, SMTP, monitoring and on-call ownership await approval. |
| Release gates | Applicable [release criteria](RELEASE_CRITERIA.md) and [remaining target evidence](V1_REMAINING_AUTHORIZATION_AND_TARGET_EVIDENCE.md) remain open. Paper and shared workflows retain separate gates. |

## Before release

- [ ] Approve scope, provider, region, budget, data retention, RPO, RTO and named operators.
- [ ] Verify protected GitHub environments and branch restrictions. Keep publication and deployment authorization unset until approved.
- [ ] Verify DNS, TLS, ingress, secret references, database roles and mail delivery on the approved target.
- [ ] Review the exact candidate CI result, vulnerability findings and immutable digest.
- [ ] Verify backup recovery and migration compatibility in an isolated target. Record the rollback decision.
- [ ] Obtain explicit approval for the artifact, environment, scope and deployment window.
- [ ] After authorized rollout, complete [production smoke](PRODUCTION_SMOKE_TEST.md) and monitor for at least 15 minutes.
- [ ] Record the owner decision and remove temporary authorization.

No production infrastructure, credentials, domains, certificates or studio activation were created during preparation.

## Candidate security check — 2026-12-26

The locally built candidate image passed the high and critical vulnerability threshold in Trivy. The [security audit](SECURITY_AUDIT.md) lists remaining medium and low findings and the scope of the scans. Hosted CI must still verify the pushed candidate. Production target evidence and release authorization remain outstanding.

## Candidate evidence and outstanding gates — 2026-12-26

The [source-bound PR receipt](go-current-evidence/run-51928919257/ci-regression.json) supports 20 local gates. The local evaluator returned `BLOCKED`. The retained supplemental snapshot still refers to an older source identity, and the hosted binding requires a successful main-branch run. No historical receipt was rewritten. Production target evidence, owner decisions, and release authorization remain outstanding.
