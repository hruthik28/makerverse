# MAKERVERSE final residual defect report

## Residual engineering completion — 2026-12-20

The [sealed residual evidence](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/manifest.json) records source `source-set-sha256:f7f7f432ffd478993f35c51dfdb8e200b9e98223c0e4bf80e4d36979f574f697` and automation `automation-sha256:01bf55deda9b401dbefbddc0de65e6844e68ada867076b12eca12d9296cfc196`. The manifest SHA-256 is `a49cef14f273c2e91a661789f8ea8f2f9fffd75e6640a37ecfa8feca0da7c0a7`.

The [canonical campaign](evidence/operational-readiness-ab5c8bee9a2c46e69205b7f3496d8cf2/manifest.json) passed 303 backend tests and 28 live Playwright tests. All 7 stages passed. The manifest and AI-only assessment verified 43 gates and 18 requests. Focused frontend unit tests passed 19 tests. Gate counts remain 22 PASS_LOCAL, 11 BLOCKED_EXTERNAL_EVIDENCE, 1 BLOCKED_OWNER_DECISION, 4 NOT_AUTHORIZED, 4 NOT_SATISFIED and 1 NOT_APPLICABLE.

See the [residual report](V1_FINAL_RESIDUAL_DEFECT_REPORT.md), [completion matrix](V1_FINAL_ENGINEERING_COMPLETION_MATRIX.md), [security audit](SECURITY_AUDIT.md), [performance audit](PERFORMANCE_AUDIT.md) and [reliability audit](RELIABILITY_AUDIT.md). Release remains **BLOCKED**. Paper runtime remains separately unauthorized. No target connection, deployment or production migration occurred.

## Residual verification — 2026-12-20

The [sealed residual evidence](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/manifest.json) records source `source-set-sha256:f7f7f432ffd478993f35c51dfdb8e200b9e98223c0e4bf80e4d36979f574f697` and automation `automation-sha256:01bf55deda9b401dbefbddc0de65e6844e68ada867076b12eca12d9296cfc196`. The manifest SHA-256 is `a49cef14f273c2e91a661789f8ea8f2f9fffd75e6640a37ecfa8feca0da7c0a7`.

The original build contained Plexus Utils 3.6.0 through Maven Resources 3.5.0 and 3.5.1 through Spring Boot Maven Plugin 4.2.0 → Maven Shade 3.6.0. Maven core already supplied 3.6.1. Plugin dependency overrides select 3.6.1 in both realms. The offline build and filesystem inspection found only 3.6.1 and 4.0.3. The fresh build scan found no CVE-2025-67030. [Resolved realms](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/raw/residual-maven-final-20261220.json) and [prior realms](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/raw/residual-maven-before-20261220.json) preserve the paths.

The advisory concerns `Expand.extractFile`. A direct class-reference scan of 68 locally cached resolved plugin artifacts found no references to `Expand` outside Plexus Utils itself. This cannot rule out reflection or indirect calls. The local build used controlled source and dependencies. Exploitability with hostile build inputs remains unproven. [Reachability inspection](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/raw/residual-plexus-before-reachability-20261220.json) records its limits. The [upstream advisory](https://github.com/advisories/GHSA-6fmv-xxpf-w3cw) identifies the patched versions.

The runtime scan reports 30 findings. The [per-finding inventory](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/raw/residual-runtime-inventory-final-20261220.json) records installed binary versions, scanner locations, distributor links, advisory descriptions, fix availability and exposure review. The previous 38 medium and 7 low findings fell after pinned Jammy updates to curl, wget, perl-base and dpkg. Remaining native-library reachability and target exposure are unproven. CVE-2026-95209 is a rejected candidate retained in the raw scanner count. Monitor distributor updates and reassess native consumers. The build scan remains separate from the runtime scan.

The final [runtime scan](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/raw/engineering-images-66250dede3db4b858eead03c43a3bb81/runtime-scan/scout.sarif.json) reports 26 medium and 4 low findings. The [build scan](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/raw/engineering-images-66250dede3db4b858eead03c43a3bb81/build-scan/scout.sarif.json) reports 49 medium and 7 low findings with no high findings.

## Residual verification — 2026-12-20

The [sealed residual evidence](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/manifest.json) records source `source-set-sha256:f7f7f432ffd478993f35c51dfdb8e200b9e98223c0e4bf80e4d36979f574f697` and automation `automation-sha256:01bf55deda9b401dbefbddc0de65e6844e68ada867076b12eca12d9296cfc196`. The manifest SHA-256 is `a49cef14f273c2e91a661789f8ea8f2f9fffd75e6640a37ecfa8feca0da7c0a7`.

The browser used Chromium 159.0.8154.6, a 1280×800 viewport and 24 sampled updates per scene. The same fixture and sampling script ran against the sealed previous preview and current preview. Each scene rendered once before sampling. The script has no additional warm-up phase. Times below are milliseconds. Whole-scene movement is a uniform translation, which now reuses projected geometry and moves one SVG group. Native titles are updated to retain current coordinates. Nonuniform edits use the full projection path. These measurements are host-specific. JavaScript heap estimates omit native rendering memory.

| Mode | Placements | FPS before / after | Frame p50 / p95 / p99 before | Frame p50 / p95 / p99 after | Update p95 before / after ms | Nodes before / after | Heap before / after MiB |
| --- | ---: | --- | --- | --- | --- | --- | --- |
| single | 10 | 60.0 / 55.4 | 16.7 / 16.7 / 16.8 | 16.7 / 16.7 / 50.0 | 2.2 / 12.4 | 35 / 36 | 7.5 / 7.7 |
| single | 100 | 60.0 / 57.6 | 16.7 / 16.7 / 16.7 | 16.7 / 16.8 / 33.3 | 11.9 / 5.8 | 305 / 306 | 10.8 / 8.8 |
| single | 500 | 57.6 / 57.6 | 16.7 / 16.8 / 33.3 | 16.7 / 16.8 / 33.3 | 8.4 / 10.2 | 1505 / 1506 | 18.3 / 11.9 |
| single | 1000 | 60.0 / 60.0 | 16.7 / 16.7 / 16.7 | 16.7 / 16.8 / 16.8 | 7.9 / 13.5 | 3005 / 3006 | 20.4 / 18.6 |
| single | 2000 | 46.4 / 45.0 | 16.7 / 33.3 / 50.0 | 16.7 / 50.0 / 50.0 | 35.4 / 34.4 | 6005 / 6006 | 42.4 / 24.7 |
| all | 10 | 60.0 / 60.0 | 16.7 / 16.7 / 16.7 | 16.7 / 16.8 / 16.8 | 1.1 / 1.3 | 35 / 36 | 45.6 / 26.6 |
| all | 100 | 60.0 / 60.0 | 16.7 / 16.7 / 16.7 | 16.7 / 16.7 / 16.7 | 5.4 / 1.8 | 305 / 306 | 27.8 / 31.6 |
| all | 500 | 57.6 / 60.0 | 16.7 / 16.8 / 33.3 | 16.7 / 16.7 / 16.7 | 16.2 / 5.8 | 1505 / 1506 | 48.6 / 29.4 |
| all | 1000 | 36.0 / 60.0 | 33.3 / 50.0 / 66.6 | 16.7 / 16.8 / 16.8 | 51.4 / 5.9 | 3005 / 3006 | 55.9 / 44.1 |
| all | 2000 | 18.2 / 57.6 | 50.0 / 83.3 / 116.7 | 16.7 / 16.8 / 33.4 | 81.6 / 12.9 | 6005 / 6006 | 60.6 / 40.6 |

The [raw scene measurements](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/raw/residual-scene-final-20261220.json) include initialization and update percentiles. Browser GPU draw calls were unavailable.

The [disposable PostgreSQL plans](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/raw/database.json) used 20,000 projects, 32,000 structurally valid synthetic Book revisions, two owner distributions, first/middle/deep keyset pages, both directions and two plan samples per case. All compared pages matched and owner isolation was checked. Median execution times in milliseconds follow.

| Sort | Existing query, existing indexes | Candidate, existing indexes | Existing query, trial indexes | Candidate, trial indexes |
| --- | ---: | ---: | ---: | ---: |
| p.updated_at | 0.404 | 9.778 | 0.416 | 9.372 |
| p.created_at | 6.436 | 11.178 | 0.378 | 9.564 |
| p.name COLLATE "C" | 6.957 | 12.910 | 0.452 | 9.536 |

The materialized candidate is slower on this fixture. The three trial indexes occupy 3,784,704 bytes. For 500 inserts, WAL changed from 275504 to 443160 bytes. For 500 updates it changed from 291836 to 469737 bytes. The existing updated sort was already fast. Created and name sorts benefited from indexes. No production query or migration changed. Index adoption requires separate migration authorization and workload review.

## Residual verification — 2026-12-20

The [sealed residual evidence](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/manifest.json) records source `source-set-sha256:f7f7f432ffd478993f35c51dfdb8e200b9e98223c0e4bf80e4d36979f574f697` and automation `automation-sha256:01bf55deda9b401dbefbddc0de65e6844e68ada867076b12eca12d9296cfc196`. The manifest SHA-256 is `a49cef14f273c2e91a661789f8ea8f2f9fffd75e6640a37ecfa8feca0da7c0a7`.

The [live export trace](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/raw/exports.json) observed two concurrent workers start and exit after client resets. A partial response delivered 32 of 1455012 bytes. Shutdown overlap was observed and the saved revision remained 1. Reopen and recovery export returned 200 and 200. The post-restart temporary-file count was 0.

Shutdown now cancels registered callers immediately even when a worker ignores interruption. Focused tests cover two concurrent cancellations, worker termination and an uncooperative dependency. The synchronous servlet cannot detect a disconnect during generation. The live workers completed after resets without observed cancellation propagation. The response may fail after HTTP headers have been sent. In-memory artifacts are fully generated before the response is returned. Cooperative interruption and the fixed worker limit bound concurrent work. No per-request native memory reclamation guarantee was established.

The [clean rebuild comparison](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/raw/residual-rebuild-fixed-20261220.json) matched application JAR hashes and installed package versions. Docker image IDs differed. Bit-for-bit image reproducibility remains unproven.

## Remaining release blockers

The [completion matrix](V1_FINAL_ENGINEERING_COMPLETION_MATRIX.md) lists every gate. Target capacity, key custody, ingress, clock authority, recovery and deployment evidence remain outstanding. Owner decisions and separate Paper and release authorization remain required. No gate was promoted by this campaign.

The [scoped cleanup check](evidence/residual-evidence-b33df94f49364a00b7a16ba677a2a758/raw/residual-cleanup-20261220.json) found no remaining containers, networks or volumes for the four checked local projects. The canonical package also records its cleanup result.
