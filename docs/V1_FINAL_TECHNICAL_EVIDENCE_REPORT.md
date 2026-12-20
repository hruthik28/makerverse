# MAKERVERSE V1 technical evidence completion

## Residual engineering completion — 2026-12-20

The [sealed residual evidence](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/manifest.json) records source `source-set-sha256:f7f7f432ffd478993f35c51dfdb8e200b9e98223c0e4bf80e4d36979f574f697` and automation `automation-sha256:01bf55deda9b401dbefbddc0de65e6844e68ada867076b12eca12d9296cfc196`. The manifest SHA-256 is `a49cef14f273c2e91a661789f8ea8f2f9fffd75e6640a37ecfa8feca0da7c0a7`.

The [canonical campaign](evidence/operational-readiness-ab5c8bee9a2c46e69205b7f3496d8cf2/manifest.json) passed 303 backend tests and 28 live Playwright tests. All 7 stages passed. The manifest and AI-only assessment verified 43 gates and 18 requests. Focused frontend unit tests passed 19 tests. Gate counts remain 22 PASS_LOCAL, 11 BLOCKED_EXTERNAL_EVIDENCE, 1 BLOCKED_OWNER_DECISION, 4 NOT_AUTHORIZED, 4 NOT_SATISFIED and 1 NOT_APPLICABLE.

See the [residual report](V1_FINAL_RESIDUAL_DEFECT_REPORT.md), [completion matrix](V1_FINAL_ENGINEERING_COMPLETION_MATRIX.md), [security audit](SECURITY_AUDIT.md), [performance audit](PERFORMANCE_AUDIT.md) and [reliability audit](RELIABILITY_AUDIT.md). Release remains **BLOCKED**. Paper runtime remains separately unauthorized. No target connection, deployment or production migration occurred.


## Large-scene performance and engineering hardening

The [new sealed package](evidence/engineering-evidence-095fcdce33f44897b631f7cc812e48f3/manifest.json) has SHA-256 `f910c4ada0267e2e00dfa43dc92cea1f499a15070638cb0ad7a8a0ff8cc4348a`. Independent verification checked 46 artifacts and replayed the canonical and AI-only assessments. Historical evidence remains intact.

The Brick preview now shares projected SVG geometry, indexes lookups and memoizes unchanged placements. At 2,000 placements, single-placement edits improved from 23.2 to 49.7 FPS in the measured browser run. Whole-scene movement remained near 18 FPS. See the [performance audit](PERFORMANCE_AUDIT.md) for all sizes, frame percentiles and limitations.

The PostgreSQL experiment compared the existing query, a two-phase candidate and a temporary composite index. The candidate improved some sort timings on project shells. The existing updated-time index was already fast on distributed timestamps. The trial index was removed. No schema or production query changed.

The runtime image moved to pinned patched-JDK Jammy. The final runtime scan reported 38 medium and 7 low findings. The build scan still reported two cached Plexus Utils versions affected by CVE-2025-67030. Build-time exploitability remains unverified. The Maven tooling stage now pins patched Guava. See the [security audit](SECURITY_AUDIT.md).

A partial PDF transfer and restart preserved the saved revision. A deterministic service test verified worker interruption on shutdown. The live shutdown request completed successfully and exact generation overlap remains unverified. See the [reliability audit](RELIABILITY_AUDIT.md).

The canonical regression passed 301 backend tests and 28 live Playwright tests. The frontend unit suite passed 18 tests. Seven canonical stages and 103 artifacts verified. The focused comparator and frontend build-context checks passed. The [canonical manifest](evidence/operational-readiness-752cd15dd1fd4480beb429862ec0b318/manifest.json) has SHA-256 `d0ae7af694f49c226a20b7faecad746d8624fe5d53552e49ddb77bd24de18f2c`.

Source identity is `0c6e218fc11458c7d2a397c79848729069fbdca0cac3df025dc09cd0bc55d18c`. Automation identity is `01bf55deda9b401dbefbddc0de65e6844e68ada867076b12eca12d9296cfc196`. Both remained stable through the canonical campaign. The technical manifest separately pins the Dockerfile and frontend build allowlist.

All 43 gate dispositions remain unchanged from the previous AI-only assessment. Release stays **BLOCKED**. Environment-specific capacity, key custody, ingress, clock authority, recovery and deployment configuration remain unverified. Product decisions and separate authorization for Paper activation and release remain outstanding. No target operations occurred.

## Previous campaign record

## Outcome

The corrected source passed the canonical local campaign and the focused technical measurements. Production release remains **BLOCKED**. No target environment was contacted and Paper runtime remains gated.

The [sealed technical package](evidence/technical-evidence-feee71d838dd44a383ba54f08751b7bc/manifest.json) has SHA-256 `9708e78ee80a2ea5ceca2153c5a3e2ff58372a1d1add40eb4bb13dcee82a6561`. Independent verification checked 20 artifacts. The [canonical manifest](evidence/operational-readiness-a6b026bf5f504cfda5b7925fa7be3241/manifest.json) has SHA-256 `f397196d85cb5e7b8d60049660815279c41389aa076a652ef4088493a2793d70`. The [AI-only assessment](evidence/ai-only-assessment-5f5a683fedca4472be9347a5fd380094/manifest.json) has SHA-256 `252b7904a5f5802817fd4f865940c8259ee632e122655ae2824746ab5d5977b1`.

Source identity `source-set-sha256:06871fe67a926b1bedd330cd9ccd926c040dfdf3e8944b0c74e879ad4cb812ff` and automation identity `automation-sha256:01bf55deda9b401dbefbddc0de65e6844e68ada867076b12eca12d9296cfc196` matched before and after the canonical run. The separately sealed Dockerfile SHA-256 is `3422721724e96d2cb1792996776bd8db84893924801d9e01a9edcd47e603133f`.

## Confirmed findings

**MV-TECH-001 · Low · API correctness.** `backend/src/main/java/com/makerverse/platform/api/ApiExceptionHandler.java` previously converted an incompatible export `Accept` header into HTTP 500. The generic exception handler caught the negotiation exception. The corrected handler returns HTTP 406 with an empty body and `Vary: Accept`. The focused regression in `ApiExceptionHandlerTest.java` failed with 500 before the fix and passed afterward. The live disposable export probe also returned 406 after the fix. Compatible export requests continued to succeed.

**MV-TECH-002 · High · Build toolchain.** The former Maven image used affected Temurin 21.0.9 for compilation. The Dockerfile now pins patched Temurin 21.0.13.1+2 for compilation and runtime and copies only Maven files from the tooling donor. The donor's outdated JVM is never executed or copied. The host Java 21.0.8 remains an external developer-toolchain upgrade item. The [vendor advisory](https://adoptium.net/news/2026/11/temurin-november-2026-cspu-java4shell) and [version observations](evidence/technical-evidence-feee71d838dd44a383ba54f08751b7bc/jdk-profiles.json) document the conditions and limits.


No confirmed Critical or High application vulnerability was established in this review. See the [security audit](SECURITY_AUDIT.md) for coverage and limits.

## Security and dependency coverage

OSV.dev was queried on 2026-12-19 for 59 resolved Maven runtime packages, including Spring Boot 4.2.0 and transitive dependencies. No matching advisories were returned. The online npm audit reported zero advisories across 95 dependencies. The separate JDK advisory assessment found the build-toolchain issue above. The package includes the resolved dependency tree, database responses and version observations. These checks do not establish complete OS image vulnerability coverage or deployed security controls.

## Measurements

The [HTTP and database results](evidence/technical-evidence-feee71d838dd44a383ba54f08751b7bc/http-db.json) include latency percentiles, sample counts, concurrency, throughput, response sizes, statuses, query plans, persistence timings and recovery observations. The [scene results](evidence/technical-evidence-feee71d838dd44a383ba54f08751b7bc/scene.json) measure the actual isometric SVG Brick preview in headless Chromium. The [studio results](evidence/technical-evidence-feee71d838dd44a383ba54f08751b7bc/studios.json) and [resource summary](evidence/technical-evidence-feee71d838dd44a383ba54f08751b7bc/resource-summary.json) preserve canonical workload observations.

Local session reads at concurrency 4 completed 30 samples with p50 38.3 ms, p95 64.7 ms and p99 77.8 ms. Other endpoint samples were deliberately small to preserve rate limits. A single login measured 131.9 ms. All measured valid requests succeeded. Invalid rotation and 2,001 placements returned 400. HTTP timings include connection, application and database work. Separate server-side application and database latency attribution remains unavailable.

The project query plans used 5,000 synthetic shells alongside two saved projects. The updated-time plan processed 5,002 rows for a 20-row page. The created-time and name sorts used sequential project scans. The equal timestamps in the fixture are a worst-case influence on ordering. No index or schema change was made. See the [performance audit](PERFORMANCE_AUDIT.md).

The local database interruption produced readiness 503 and recovered in approximately 13.9 seconds after restart. Application restart recovered in approximately 4.1 seconds. The authenticated reopen returned 200 and revision 4 remained intact. A stale save returned 409. See the [reliability audit](RELIABILITY_AUDIT.md).

The local operational probes also rejected connection saturation, timed out a slow query, and recovered readiness after all 10 application pool connections were blocked. A 16 MiB bounded allocation left readiness healthy. Export service tests cover capacity, timeout, output limits and blocked designs. A partially delivered network response and target failover were not independently injected. See the [reliability audit](RELIABILITY_AUDIT.md) for scope.

## Verification and boundaries

The canonical run passed 300 backend tests, 28 live Playwright tests and 15 frontend unit tests. Seven campaign stages and 103 artifact hashes verified. The AI-only evaluator verified 43 gates and 18 requests. Three focused Python tests and four focused API-handler tests passed. The scoped cleanup check reported zero containers, networks and volumes remaining for the benchmark project.

The [technical matrix](V1_TECHNICAL_EVIDENCE_MATRIX.md) preserves all current dispositions and historical request outcomes. No gate transitioned because of this campaign. The 43 dispositions remain 22 PASS_LOCAL, 11 BLOCKED_EXTERNAL_EVIDENCE, 1 BLOCKED_OWNER_DECISION, 4 NOT_AUTHORIZED, 4 NOT_SATISFIED and 1 NOT_APPLICABLE. Hosted capacity, key custody, ingress, clock authority, recovery objectives and deployment configuration still need genuine environment evidence. OD-07, shared scope and release require explicit product decisions. Paper activation requires separate authorization after readiness. Historical Paper source bytes remain unavailable.

No production deployment, target connection, Paper activation, schema change or Git operation occurred. Built-in migrations ran only in the authorized disposable stack. Local recovery timings do not establish production recovery objectives.
