# V1 local performance audit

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


## Large-scene hardening

The [sealed benchmark](evidence/engineering-evidence-095fcdce33f44897b631f7cc812e48f3/manifest.json) compares the same headless Chromium 159.0.8154.6 viewport at 1280x800. Each case uses 24 updates. Single mode changes one placement. All mode moves every placement. These results describe one run per side and can vary with scheduling and garbage collection.

| Mode | Placements | FPS before | FPS after | Frame p50 / p95 / p99 before (ms) | Frame p50 / p95 / p99 after (ms) |
| --- | ---: | ---: | ---: | --- | --- |
| single | 10 | 55.4 | 60.0 | 16.7 / 16.8 / 50.0 | 16.7 / 16.7 / 16.8 |
| single | 100 | 60.0 | 60.0 | 16.7 / 16.7 / 16.7 | 16.7 / 16.7 / 16.8 |
| single | 500 | 55.4 | 60.0 | 16.7 / 33.2 / 33.4 | 16.7 / 16.8 / 16.8 |
| single | 1000 | 45.0 | 60.0 | 16.7 / 49.9 / 50.0 | 16.7 / 16.8 / 16.8 |
| single | 2000 | 23.2 | 49.7 | 33.4 / 66.7 / 116.7 | 16.7 / 33.4 / 49.9 |
| all | 10 | 60.0 | 60.0 | 16.7 / 16.8 / 16.8 | 16.7 / 16.8 / 16.8 |
| all | 100 | 60.0 | 60.0 | 16.7 / 16.7 / 16.8 | 16.7 / 16.8 / 16.8 |
| all | 500 | 53.3 | 55.4 | 16.7 / 33.3 / 33.3 | 16.7 / 16.8 / 49.9 |
| all | 1000 | 33.5 | 34.3 | 33.3 / 66.6 / 66.7 | 33.3 / 50.0 / 50.0 |
| all | 2000 | 18.2 | 18.5 | 50.0 / 83.4 / 116.7 | 50.1 / 66.7 / 83.3 |

The SVG preview now indexes parts and bounds, projects each distinct size and color once per scene, and reuses its geometry through SVG use elements. Memoized placement components retain unchanged nodes. Painter ordering, rotation, bounds and titles remain intact. At 2,000 placements the visible DOM count fell from 10,000 to 6,005 in the sampled run. The browser does not expose GPU draw calls here. SVG references can still incur rendering work. Whole-scene updates remained near 18 FPS.

The [raw scene results](evidence/engineering-evidence-095fcdce33f44897b631f7cc812e48f3/engineering-scene-after-20261219.json) include initialization, update percentiles, DOM counts and estimated JS heap. A separate [removal probe](evidence/engineering-evidence-095fcdce33f44897b631f7cc812e48f3/engineering-scene-after-disposal-20261219.json) found zero remaining use elements and definitions after clearing the scene. Heap estimates do not establish garbage collection or native memory release.

### PostgreSQL experiment

The [disposable query plans](evidence/engineering-evidence-095fcdce33f44897b631f7cc812e48f3/probe/database.json) used 10,000 project shells across two owners, including 8,000 for the selected owner, with distributed timestamps and ties. Each value is the median of three EXPLAIN ANALYZE runs. The candidate materializes a page before the revision join and checks revision existence before limiting. The first-page results matched in both directions.

| Sort | Original median ms | Candidate median ms |
| --- | ---: | ---: |
| p.updated_at ASC | 0.179 | 0.158 |
| p.updated_at DESC | 0.179 | 0.203 |
| p.created_at ASC | 5.759 | 1.916 |
| p.created_at DESC | 3.616 | 1.638 |
| p.name COLLATE "C" ASC | 6.556 | 3.010 |
| p.name COLLATE "C" DESC | 8.771 | 6.640 |

The updated-time sort already used the owner index efficiently. A trial owner, updated-time and ID index occupied 606,208 bytes and measured 0.108-0.152 ms for the descending query. It was removed and its removal verified. The candidate helped created-time and name sorts on this shell-only fixture. Saved-revision workloads, cursor pages and write overhead were not established by this experiment. No production query, index or schema change was made.

### Export workloads

The canonical local [resource summary](evidence/operational-readiness-752cd15dd1fd4480beb429862ec0b318/resource-summary.json) records two 2,000-placement runs per format. CSV sequential and concurrent medians were 1,441 and 1,396 ms. PDF medians were 1,763 and 1,621 ms. Maximum sampled process RSS was 119,259,136 bytes for CSV and 157,618,176 bytes for PDF. The container limit was 1 GiB. These local samples do not establish hosted capacity.

### Repeatable comparisons

Use the commands below from the repository root. Each scene output must be a new file. Compare runs on the same host and browser. Enforcement is opt-in and requires at least three runs on each side.

~~~powershell
python -B ops/engineering-hardening/scene.py --output <new-scene.json>
python -B ops/engineering-hardening/compare.py --before <baseline.json> --after <candidate.json>
python -B ops/engineering-hardening/compare_workloads.py --kind database --before <baseline-db.json> --after <candidate-db.json>
python -B ops/engineering-hardening/compare_workloads.py --kind api --before <baseline-http-db.json> --after <candidate-http-db.json>
python -B ops/engineering-hardening/compare_workloads.py --kind exports --before <baseline-resource.json> --after <candidate-resource.json>
~~~

The API and export tools reuse the existing disposable technical and canonical resource runners. Comparisons require matched workloads and a controlled host. Ordinary CI does not enforce timing thresholds.

Run `python -B ops/technical-evidence/run.py` for current local HTTP latency and export observations. Run `python -B ops/engineering-hardening/run.py` for the disposable query and interruption probes. The earlier HTTP evidence remains available in the previous campaign package. The application API and dependency versions were unchanged in this campaign.

## Previous campaign record

## Technical evidence follow-up — 2026-12-19

The [sealed focused results](evidence/technical-evidence-feee71d838dd44a383ba54f08751b7bc/manifest.json) cover the corrected local source. Times are milliseconds. HTTP includes connection establishment, application work and database access. Server processing and network time were not independently instrumented. Each endpoint had one warm-up. Samples are small and descriptive.

| Endpoint | Samples | Concurrency | p50 | p95 | p99 | Requests/s | Error rate |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| session | 30 | 4 | 38.3 | 64.7 | 77.8 | 95.6 | 0% |
| project-list | 4 | 2 | 146.7 | 167.4 | 167.4 | 12.3 | 0% |
| project-detail | 4 | 2 | 38.9 | 101.3 | 101.3 | 28.4 | 0% |
| book-calculation | 3 | 1 | 20.0 | 22.3 | 22.3 | 48.3 | 0% |
| brick-calculation | 3 | 1 | 27.3 | 43.2 | 43.2 | 30.9 | 0% |
| book-revision | 3 | 1 | 47.3 | 47.6 | 47.6 | 21.4 | 0% |
| brick-revision | 3 | 1 | 47.9 | 51.3 | 51.3 | 20.7 | 0% |
| book-pdf | 2 | 1 | 53.3 | 57.7 | 57.7 | 17.8 | 0% |
| book-svg | 2 | 1 | 50.7 | 53.6 | 53.6 | 18.9 | 0% |
| brick-csv | 1 | 1 | 25.0 | 25.0 | 25.0 | 38.6 | 0% |
| brick-pdf | 1 | 1 | 46.9 | 46.9 | 46.9 | 20.9 | 0% |

One CSRF bootstrap took 77.8 ms and one login took 131.9 ms. Three Book revision saves had p50 91.3 ms and p95 101.4 ms. A stale save returned 409. Invalid rotation and 2,001 placements returned 400. The incompatible export Accept header returned 406.

### PostgreSQL

The synthetic dataset contained 5,000 additional owner-scoped project shells. EXPLAIN ANALYZE with buffer statistics recorded 4.048 ms for updated-time ordering, 2.095 ms for created-time and 2.249 ms for name. The updated-time plan processed 5,002 rows for 20 results and materialized the revision side 5,002 times. The other sorts scanned the project table. Equal fixture timestamps affect ordering. The application uses one joined query per page. The activity snapshot showed 10 idle connections and one active connection with a 2.4 ms transaction age. This snapshot cannot establish pool wait or transaction duration distributions. No index or schema change was made.

### Isometric Brick preview

Headless Chromium 159.0.8154.6 at 1280x800 rendered the actual SVG preview. Each scene ran 12 position updates scheduled with animation frames. Frame intervals include update work and browser scheduling. Heap figures are browser estimates and exclude GPU and native memory.

| Placements | Init ms | Update p50 ms | Update p95 ms | Frame p95 ms | Estimated FPS | JS heap MiB |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 10 | 11.7 | 1.8 | 19.4 | 33.2 | 55.4 | 8.2 |
| 100 | 14.6 | 7.0 | 9.6 | 16.8 | 60.0 | 11.6 |
| 500 | 32.4 | 13.2 | 17.5 | 16.8 | 60.0 | 20.0 |
| 1000 | 22.6 | 28.7 | 71.9 | 66.7 | 27.7 | 37.4 |
| 2000 | 45.8 | 51.4 | 81.0 | 83.4 | 18.0 | 73.6 |

The component projects and sorts boxes and creates three SVG polygons per placement. It searches the part list and optional bounds for each placement and recreates projected geometry on render. Large scenes show frame-time degradation. Headless timings depend on the host and do not establish physical-device performance.

### Exports

The [studio results](evidence/technical-evidence-feee71d838dd44a383ba54f08751b7bc/studios.json) record four private Paper families, 450 Book tuples and Brick workloads. The [resource summary](evidence/technical-evidence-feee71d838dd44a383ba54f08751b7bc/resource-summary.json) records two local runs per Brick format at 2,000 placements under a 1 GiB limit. CSV sequential median was 954 ms and concurrent median 1,053 ms, producing 449 bytes. PDF sequential median was 1,178 ms and concurrent median 1,132 ms, producing 1,455,012 bytes. Maximum sampled process RSS was 122,417,152 bytes for CSV and 158,482,432 bytes for PDF. Sampled cgroup current peaked at 521,830,400 and 361,603,072 bytes respectively and includes other work and cache. Native memory and worker allocation were unavailable in these isolated runs. Separate canonical worker-allocation measurements are preserved in the studio log. Book produced at most 68,479 PDF bytes and 24,580 ZIP bytes. Paper derivations remained private.

### Reproduction

Use the authorized local disposable Docker Desktop context. The runner provisions its uniquely named local stack, performs built-in disposable migrations and verifies ownership before cleanup. The browser harness requires installed frontend dependencies and Chromium. Each run creates a new output directory.

~~~powershell
python -B ops/technical-evidence/run.py
mvn -o -f backend/pom.xml dependency:tree '-DoutputType=text' '-DoutputFile=target/technical-dependency-tree.txt' -Dscope=runtime
python -B ops/technical-evidence/dependencies.py --output <new-osv-result.json>
python -B -m unittest discover -s ops/technical-evidence -p "test_*.py"
~~~

The dependency query sends public Maven coordinates and versions to OSV.dev. Run the online npm audit against the approved public registry when network access is authorized. The sealed package contains the exact scripts and results. Use studios.py with a verified canonical manifest and its SHA-256 to extract studio measurements. Use seal.py seal with the focused run directory and verified AI-only assessment to create a new package. Verify its independently recorded hash with seal.py verify.

## Measurement scope

The sanctioned local campaign records resource samples in its `resource-summary.json`, `resource-raw.log` and `resource-run.json`. The [final report](V1_FINAL_UNBLOCKING_REPORT.md) identifies the sealed package and its hash. The [OD-07 evidence procedure](closure/resource.md) explains the collection method and target requirements.

The workload uses synthetic Brick designs, sequential and concurrent CSV/PDF generation in disposable local processes. Record elapsed time, worker allocation, JVM heap/nonheap, process RSS and cgroup usage separately. A sampled cgroup value can include other processes and cache and may miss short peaks. Worker allocation is not retained memory.

## Interpretation and limits

The local service bounds generation concurrency, time and artifact size. Its candidate values remain subject to OD-07 review. The local benchmark cannot establish target capacity or approved limits. Database queries, browser rendering, large 3D scenes and deployed API latency require representative measurement before capacity claims can be made. Existing browser regression exercises rendering and interaction, but does not supply a production performance profile.

## Current-source observations

The successful browser and backend regression recorded 2,000-placement Brick CSV generation in 960â€“1,403 ms and PDF generation in 1,050â€“1,069 ms across three samples. CSV produced 449 bytes and PDF produced 1,455,012 bytes. Worker allocation was about 1.67 MB for CSV and 39.1â€“39.6 MB for PDF. These are local synthetic observations with test overhead.

The Book workload exercised 450 supported tuples. The largest PDF and SVG ZIP were 68,479 and 24,580 bytes. The largest combined generation time was 32.4 ms. Paper exercised three repeated PDF and ZIP derivations for each of four families, with elapsed times of 38.8â€“82.5 ms per family. See the [regression log](evidence/operational-readiness-1f5ac00ac3b44eacb1f12c391d959115/regression.log) for provenance.

The sealed [isolated resource summary](evidence/operational-readiness-1f5ac00ac3b44eacb1f12c391d959115/resource-summary.json) records two runs per format under a 1 GiB cgroup limit. CSV sequential median was 983 ms and concurrent median was 1,000 ms. PDF sequential median was 1,148 ms and concurrent median was 1,310 ms. Maximum sampled process RSS was 123,965,440 bytes for CSV and 150,949,888 bytes for PDF. Maximum sampled cgroup current was 697,675,776 and 532,893,696 bytes respectively. The cgroup figures include other work and cache.

Use the local resource runner and the authorized target procedure in the linked evidence guide for repeatable measurements. Target collection requires separate authorization and representative workload identity. Review memory accounting, correctness and cleanup alongside timings.
