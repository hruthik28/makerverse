# Production readiness closure campaign

## Scope

The campaign began at integrated main `53b03c617eef9d1c0ee590f288f523b5009d7167`. PRs #1–#7 were merged and their merge commits were verified in main ancestry. [Main CI](https://github.com/hruthik28/makerverse/actions/runs/50726347080) passed. Work was isolated from the existing dirty workspace. Graphify dependency discovery was checked against the actual source and tests.

The [assessment](PRODUCTION_READINESS_ASSESSMENT.md) remains **NO_GO**. The [new local evidence summary](evidence/production-closure-a9ce1e92acbe49c096cdc9c4b82203a8/summary.json) describes observations and their limits. The summary manifest protects its bytes, without attesting target conditions or owner approval.

The [dependency inventory](evidence/production-closure-a9ce1e92acbe49c096cdc9c4b82203a8/dependencies.json) lists the 199 scanned coordinates. The [manifest](evidence/production-closure-a9ce1e92acbe49c096cdc9c4b82203a8/manifest.json) has SHA-256 `d3f8f79a44a45c5dbf9dd56b4a3dd1d713c74dba0c3af1433eab7c844b544544`. These hashes refer to Git file bytes. The source identity in the summary was independently evaluated on the proposed Git bytes.

## Integration status

[PR #8](https://github.com/hruthik28/makerverse/pull/8) and [PR #9](https://github.com/hruthik28/makerverse/pull/9) were merged in order. The [publication plan](CHANGE_PUBLICATION_PLAN.md) records the merge SHAs and hosted runs. The local observations below retain their original scope and do not authorize release.

## CSRF investigation

Hosted [run 50722677579](https://github.com/hruthik28/makerverse/actions/runs/50722677579) failed once in `CsrfHttpFlowTest` and passed on retry. The retained log identifies the class and one failure among five tests. The database runner withheld the assertion, so the exact original assertion and cause cannot be recovered from that log.

Eight isolated runs passed all five tests. Forced JUnit parallel execution reproduced interference in the shared Spring Mockito `JdbcTemplate`, including conflicting return types and interaction assertions. Serializing methods in that class restored five passing tests with parallel execution enabled. This fixes a demonstrated isolation defect. It does not prove that the hosted failure had the same cause.

The post-merge parallel audit also reproduced shared-mock interference in `SecurityBoundaryTest`, with authentication responses of 401 where 404 and 503 were expected. Its methods now run on the same thread. CI explicitly exercises both classes with parallel execution enabled. The sealed summary below retains the source identity from the earlier campaign and does not attest this later test change.

The application still checks exact origin or referer and a database-bound CSRF token on unsafe requests. Session cookies and token rotation remain covered by HTTP and PostgreSQL tests. A database failure denies the request. The full backend verification reported 307 tests with 88 skipped on the host. The disposable PostgreSQL run separately exercised the integration suites.

## Security and configuration

The source review covered opaque session lookup and revocation, credential version checks, CSRF bootstrap and cookie binding, owner-scoped persistence, request validation and generic problem responses. Rate limiting uses persistent controls. Client address resolution ignores forwarded values unless an explicitly trusted proxy is configured and supplies one valid address. Actual ingress trust and spoofing resistance remain target checks.

The application now emits a same-origin Content Security Policy, same-origin referrer policy, and the existing frame and content-type protections. Inline styles remain allowed for the UI. Same-origin requests are enforced by the CSRF policy; no general cross-origin access is enabled. Packaged browser smoke passed with these headers.

Production configuration validates TLS database settings, origin, key rings and mail settings. Runtime and migration roles are separate. The image runs as UID/GID 10001 and has a readiness health check. Production secrets, key rotation custody, trusted proxy behavior and log sinks require target evidence. No production values were used.

[PR #8 CI](https://github.com/hruthik28/makerverse/actions/runs/50731498786) passed all five jobs. Dependency Review found no high-or-higher vulnerable packages. The runtime image scan reported zero high or critical findings and generated a 212-component SBOM. The SBOM was transient and its digest is recorded in the inventory. Lower-severity image findings are outside that CI threshold.

The local npm audit reported zero advisories. OSV returned no matches for 199 unique locked npm and resolved Maven coordinates at scan time. Reproduce with `npm audit --json` in `frontend`, then `mvn -B -C org.apache.maven.plugins:maven-dependency-plugin:3.11.0:list -DincludeScope=test -DoutputFile=target/ci-dependencies.txt` in `backend`, followed by `python -B ops/ci/scan-dependencies.py` at the root. These checks cover published advisories for those coordinates. They do not establish runtime reachability or absence of vulnerabilities. The hosted image scan and SBOM are separate checks.

Confirmed source finding was the missing explicit browser policy. No confirmed exploitable dependency vulnerability was identified by the coordinate scan. Native OS findings from earlier scans require version and reachability review against each new image. Deployment-dependent exposure includes proxy trust, TLS termination, key custody, mail and log retention. False-positive candidates require evidence of rejection or non-reachability before dismissal.

## Disposable operations

Run `python -B ops/ci/verify-database.py --local-desktop --operations` with local Docker Desktop, JDK and Node dependencies available. The opt-in probe runs against the generated local Compose project only. The runner removes inherited application and Compose overrides and disables automatic environment-file loading. The packaged application keeps gated runtimes disabled. The existing Paper HTTP integration test uses its explicitly scoped private Spring test context and MockMvc.

Fresh migration and schema privileges, migration upgrade compatibility, PostgreSQL integration suites, backup integrity, isolated restore and cross-cluster recovery passed. Packaged browser smoke passed. The failure probe observed liveness 200 and readiness 503 during database interruption, readiness 200 after restart, rejected excess database connections, a timed-out slow query and readiness 503 under ten blocked pool connections. Readiness recovered to 200. A bounded 16 MiB memory charge preserved readiness and was removed. Disposable containers, volumes and networks were removed.

Export lifecycle tests passed locally, including shutdown and cancellation cases. The [historical live export exercise](V1_FINAL_RESIDUAL_DEFECT_REPORT.md) observed client resets, restart and unchanged saved revisions for its recorded source. A synchronous response cannot guarantee immediate cancellation after a client disconnect. No new live gated export was activated for this campaign. Per-request native memory reclamation remains unproven.

## Capacity and accessibility

The [resource policy proposal](PRODUCTION_RESOURCE_POLICY.md) retains candidate limits and workload definitions. At 2,000 placements, the local scene-only benchmark measured full calculation p50 1.1 ms and p95 1.3 ms, and single-coordinate edit p50 0.6 ms and p95 0.9 ms. It excludes rendering and paint. The private Paper workload checked four families with three deterministic runs each. The Book workload checked 450 cases with maximum PDF 68,479 bytes and SVG ZIP 24,580 bytes. Local test timings and allocation observations depend on the host. No production numerical limits were approved.

Playwright ran the prototype accessibility scan across responsive states with no reported axe WCAG 2.2 A/AA or WCAG 2.1 AA violations. Two additional tests verified keyboard dismissal and focus restoration in the dashboard confirmation, and dashboard reflow at a 320 CSS-pixel viewport. Packaged smoke separately checked the served application. These tests do not establish all manual keyboard flows, screen-reader usability, actual 400% zoom, physical-device behavior or accessible 3D manipulation. Retain manual and owner visual review as open evidence.

## Historical provenance

The original Paper manifest is pinned by SHA-256 `8ae7e1c5a8030629289f465a83e1534fdc190b97deec17f5647bca7873f8208c`. Its source hash is `3075b2afc8a33a025a6129580f00b79d461bfebefb1d2c153e6825dc5d863f65`. The registry has a different, malformed value. The new read-only [Git object audit](../ops/ci/audit_paper_git_objects.py) found one matching blob in the available local object store, but no reachable commit associating that blob with the recorded source path. A blob match cannot establish which bytes ran in the original sanctioned execution.

Run `python -B ops/ci/audit_paper_git_objects.py` to inspect the available objects. A fresh clone may lack the local object. Obtain the original execution source or container attestation and custody record from the custodian. The registry discrepancy requires a separately reviewed metadata correction. Historical manifests and hashes remain unchanged.

The separate fast-track scoped verifier passed current-source validation and returned `HISTORICAL_PROVENANCE_UNRESOLVED` because its pinned manifest was unavailable in the integrated checkout. The complete acceptance evaluator also rejected 21 old local records for source-identity mismatch on integrated main Git bytes. These are distinct from the Paper execution-custody gap. See the [acceptance status](V1_FINAL_ACCEPTANCE_STATUS.md).
