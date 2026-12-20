# V1 local reliability audit

## Residual verification — 2026-12-20

The [sealed residual evidence](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/manifest.json) records source `source-set-sha256:f7f7f432ffd478993f35c51dfdb8e200b9e98223c0e4bf80e4d36979f574f697` and automation `automation-sha256:01bf55deda9b401dbefbddc0de65e6844e68ada867076b12eca12d9296cfc196`. The manifest SHA-256 is `a49cef14f273c2e91a661789f8ea8f2f9fffd75e6640a37ecfa8feca0da7c0a7`.

The [live export trace](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/raw/exports.json) observed two concurrent workers start and exit after client resets. A partial response delivered 32 of 1455012 bytes. Shutdown overlap was observed and the saved revision remained 1. Reopen and recovery export returned 200 and 200. The post-restart temporary-file count was 0.

Shutdown now cancels registered callers immediately even when a worker ignores interruption. Focused tests cover two concurrent cancellations, worker termination and an uncooperative dependency. The synchronous servlet cannot detect a disconnect during generation. The live workers completed after resets without observed cancellation propagation. The response may fail after HTTP headers have been sent. In-memory artifacts are fully generated before the response is returned. Cooperative interruption and the fixed worker limit bound concurrent work. No per-request native memory reclamation guarantee was established.

The [clean rebuild comparison](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/raw/residual-rebuild-fixed-20261220.json) matched application JAR hashes and installed package versions. Docker image IDs differed. Bit-for-bit image reproducibility remains unproven.


## Export interruption and recovery hardening

The [local export probe](evidence/engineering-evidence-095fcdce33f44897b631f7cc812e48f3/probe/exports.json) used a saved 2,000-placement Brick revision. A client reset before headers was attempted. A second client received HTTP 200 and 32 bytes of a 1,455,012-byte PDF before resetting the connection. The saved revision remained at version 1 and reopened successfully.

A shutdown was requested while another export request was in flight. That request returned a complete 200 response. The app recovered readiness after about 15.9 seconds including polling. Exact overlap with server-side generation was not instrumented. The focused service test separately verifies that shutdown interrupts a blocked worker without returning an artifact.

The post-restart temporary-file count was zero. Sampled container memory fell from 429.2 MiB to 302.1 MiB across restart. These observations do not prove per-request memory release or stream closure under every disconnect. The export endpoint generates bounded in-memory bytes before writing the response. The current cancellation path remains cooperative.

The canonical campaign also passed pool, timeout, bounded memory, migration and recovery probes. Disposable cleanup was verified with no remaining containers, networks or volumes. No target recovery or rollback was exercised.

## Previous campaign record

## Technical evidence follow-up — 2026-12-19

The [focused local results](evidence/technical-evidence-feee71d838dd44a383ba54f08751b7bc/http-db.json) record a controlled stop of the disposable database. Readiness returned 503 and recovered in approximately 13.9 seconds after restart. An application restart recovered in approximately 4.1 seconds. An authenticated reopen returned 200, and the saved Book revision remained at version 4. A stale save returned 409. These timings include readiness polling overhead.

The [canonical operational report](evidence/operational-readiness-a6b026bf5f504cfda5b7925fa7be3241/operations-report.json) covers pool saturation, query timeout and bounded memory pressure. The canonical regression also exercised disposable migration and backup/restore checks. Export cancellation and cleanup remain cooperative within the existing service design. No target failover, rollback or production recovery objective was established.

The [operational probe results](evidence/operational-readiness-a6b026bf5f504cfda5b7925fa7be3241/operations-report.json) record connection-limit rejection and a slow-query timeout. Blocking all 10 application pool connections produced readiness 503, followed by 200 after recovery. A bounded 16 MiB allocation left readiness healthy. The canonical campaign also passed 14 disposable backup failure scenarios and 11 cross-cluster failure scenarios.

The export service regression covers saturation, timeout, output limits and blocked designs. It establishes fail-closed artifact generation within the tested cases. A partial network transfer was not separately interrupted. Cancellation remains cooperative, so work can outlast the caller deadline when a dependency ignores interruption.

## Scope

The source review covers persistence, revision and receipt handling, failure paths, export execution, frontend session state and local lifecycle cleanup. The [final report](V1_FINAL_UNBLOCKING_REPORT.md) identifies the current-source regression and its limits.

| Area | Behavior and verification |
| --- | --- |
| Transactions and revisions | Review `BookMutationCoordinator`, `MutationRecoveryStore`, studio persistence and receipt retention together. Owner-scoped reads and revision checks protect the saved state. Local PostgreSQL integration and browser tests exercise save, reopen and conflicts. |
| Concurrent updates | Mutation receipts and revision preconditions support replay and conflict handling within their documented scope. Shared cross-studio recovery and deletion remain separately authorized work. |
| Session failures | The frontend clears cached CSRF state on protected-session expiry. Concurrent bootstrap now shares one request, and invalidated responses cannot repopulate the cache. Focused tests cover both cases. |
| Export failure | `BrickRevisionExportService` bounds concurrency and deadlines, rejects saturation and cancels interrupted work. Generation checks interruption. Cooperative cancellation can outlast the caller deadline if a dependency does not respond to interruption. |
| Startup and shutdown | Local disposable startup and teardown are exercised by the sanctioned runner. Its cleanup verification is recorded in the sealed campaign. External dependency failover and recovery require authorized target evidence. |
| Geometry and limits | Paper and Book calculations and Brick validation have deterministic domain tests. Unsupported Paper runtime activation remains gated. Invalid and extreme inputs must continue to be rejected at the boundary. |
| Recovery | Local migration and recovery validators check procedure contracts. Distinct-cluster restore, compatibility, privilege checks and measured RPO/RTO remain WP13/WP14 operator responsibilities. |

## Remaining limitations

No target outage, backup restore, failover or rollback was executed. Local tests do not establish target recovery objectives or operational availability. External evidence and owner authorization remain required. Follow the [target procedures](closure/V1_TARGET_COLLECTION_PROCEDURES.md) and preserve historical records.
