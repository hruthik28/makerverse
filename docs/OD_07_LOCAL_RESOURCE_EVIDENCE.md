# OD-07 local resource evidence

## Repeated local measurement — 2026-12-19

The [gate report](ACCEPTANCE_GATES_EXHAUSTION_20261219.md) records two independent CSV and PDF invocations with the bounded Linux harness. The resource log `evidence/acceptance-gates-20261219/linux-resource.log` (retained outside this checkout; [hash manifest](evidence/acceptance-gates-20261219/manifest.json)) contains the sampled metrics. Target capacity and owner limit approval remain outstanding.

## Isolated Linux observations — 2026-12-18

The CSV and PDF shell invocations passed in a network-disabled local Linux amd64 container with a 1 GiB limit. [Measurements and image identity](evidence/wp12-20261218-integrity/measurement.json) record process RSS, JVM heap/nonheap and cgroup current separately. Native snapshots were unavailable and worker allocation was not measured by these invocations. Script tests covered invalid inputs, missing tools, version failures, failed workloads, missing or malformed measurements, interruption and cleanup. The cgroup includes other processes and cache. Target memory capacity and OD-07 approval remain outstanding.

## Gates-exhaustion full run — 2026-12-18

The final sanctioned suite ran three 2,000-placement CSV samples in 1,035.454–1,793.930 ms (median 1,073.991 ms), allocating 1,670,128–1,670,208 worker bytes. PDF took 1,074.024–1,160.926 ms (median 1,129.440 ms), allocating 39,099,392–39,627,448 worker bytes. Output sizes were 449 and 1,455,012 bytes respectively.

The shared test JVM's PDF workload sampled 309,297,152 bytes of process RSS, 95,349,280 heap bytes, 30,721,560 nonheap bytes and 938,827,776 cgroup-current bytes. The cgroup limit was unavailable. The process and cgroup include other work, so this cannot establish the proposed 70% container RSS ceiling. Separate host-format checks passed; the Linux shell procedure and target-equivalent workload remain unverified. All limits remain candidates.

## Isolated memory measurement

On Linux with JDK 21 and Maven, run `sh ops/measure-brick-export-memory.sh CSV` and `sh ops/measure-brick-export-memory.sh PDF` from the repository root. Each invocation forks a separate test JVM for one sequential and two concurrent 2,000-placement exports of the specified format and requests JVM native memory tracking. No database or server is started. The test defaults to PDF when run as part of the normal suite.

The test samples process RSS, JVM heap and nonheap usage and cgroup v2 memory.current every 10 ms. It also reports the process lifetime RSS high-water mark and cgroup memory.max when available. A bounded jcmd invocation requests a native memory summary after generation. Its total reserved/committed values are JVM accounting, not resident native memory. Sampling can miss short peaks, cgroup usage includes other processes, and the high-water mark includes JVM startup. No values are inferred when the OS or attach mechanism is unavailable.

An earlier Windows host focused run passed 1/1. It reported sampled heap 104,387,536 bytes and nonheap 21,622,800 bytes. Linux RSS and cgroup values were unavailable, and jcmd timed out. The Linux script and target container peak RSS remain unverified. The 70% candidate requires measurement in a representative isolated container with its actual memory limit and concurrent load. Native memory tracking adds overhead. The sampled cgroup current value includes other processes and cache and is not container RSS; compare it with the configured limit only as supplementary evidence. The test samples process-wide memory and cannot attribute a peak to an individual export. For container-level evidence, use the deployment environment's actual limit and independent container memory accounting during representative load.

The separate-format Windows host checks on 2026-12-18 each passed 1/1 (0 failures, errors or skips). CSV produced 449 bytes and PDF 1,455,012 bytes; each run also checked two concurrent outputs against the sequential size. Sampled heap/nonheap were 30,228,656/19,798,752 bytes for CSV and 146,383,976/22,448,384 bytes for PDF. Linux RSS and cgroup readings returned unavailable and the native summary was unavailable in both runs. These checks validate workload execution, not the Linux shell invocation or target memory ceiling.

OD-07 authorizes evaluation only. The proposed bounds remain unapproved. This record covers the Brick current-saved-revision export path and does not establish target capacity.

## Method

The sanctioned backend suite runs `BrickRevisionExportServiceTest` and `BrickExportAllocationEvidenceTest`. The former exercises sequential CSV/PDF generation for 2,000 synthetic placements, two simultaneous PDF requests, deterministic output, blocked designs, byte limits, capacity rejection and timeout cancellation. The latter measures elapsed time, completed size and the worker's approximate heap allocation delta for each format. Measurements begin in the catalogue resolver and end after generation completes. They exclude input construction and caller-side response copies.

The JVM allocation counter measures bytes allocated, including objects later collected. It does not measure retained heap, process RSS, container peak memory, or production capacity. The Linux process high-water mark in the concurrent test includes earlier tests and is not attributable to an individual export. Unsupported JVM counters are reported as unavailable.

## Candidate disposition

| Candidate | Local evidence and recommendation |
|---|---|
| 2,000 placements | Exercise the existing candidate with deterministic synthetic designs. Retain as a candidate pending representative workload and owner disposition. |
| 50 MiB completed artifact | The local service currently uses a stricter 10 MiB candidate guard. Compare measured output sizes with both candidates. Neither value is approved as a production limit. |
| 30 seconds | Exercise sequential and concurrent timings and the timeout path. Retain for target-equivalent latency evaluation. Cancellation is cooperative and requires target load evidence. |
| Two concurrent exports | Exercise two requests and rejection when slots are occupied. Retain as a candidate until capacity and latency are measured under representative load. |
| Peak RSS below 70% of container memory | Local worker allocation and JVM high-water values cannot establish this condition. Measure container RSS under target-equivalent concurrent load and obtain owner disposition. |

Pagination and request/configuration limits require their own workload evidence. No production limits, deployment capacity or release approval follow from this local exercise.

## Focused host measurement, 2026-12-18

The latest focused run passed **4/4** with zero failures, errors or skips. It additionally verifies exact artifact-byte limit acceptance, one-byte-short rejection for both formats, and 2,000/2,001 placement parsing boundaries.

| Format | Bytes | Sequential min / median / max (ms) | Concurrent request times (ms) | Wall time (ms) |
|---|---:|---|---|---:|
| CSV | 449 | 2119.070 / 2201.641 / 2273.033 | 2340.606 / 2340.524 | 2347.066 |
| PDF | 1,455,012 | 2228.321 / 2233.007 / 2361.811 | 3127.080 / 3124.656 | 3128.659 |

The latest worker allocation ranges were 1,622,240–1,670,184 bytes for CSV and 38,745,248–39,291,120 bytes for PDF. These are host observations, and the full-run environment can differ.

### Earlier three-sample run

Latest focused `mvn -B -Dtest=BrickExportAllocationEvidenceTest test` passed **2/2** with zero failures, errors or skips. Each format used three sequential samples and two concurrent requests on the host JVM. All used the same synthetic 2,000-placement design.

| Format | Bytes | Sequential min / median / max (ms) | Worker allocation range (bytes) | Concurrent request times (ms) | Wall time (ms) |
|---|---:|---|---|---|---:|
| CSV | 449 | 1,609.581 / 1,736.131 / 1,737.459 | 1,622,208–1,622,272 | 3,834.647 / 3,887.447 | 3,898.708 |
| PDF | 1,455,012 | 1,655.902 / 1,797.962 / 1,863.892 | 38,548,960–39,579,528 | 3,411.085 / 3,410.912 | 3,412.658 |

These small samples include startup effects and are insufficient to estimate tail latency. The proposed 50 MiB size and 30-second deadline comfortably exceed these observed outputs and timings, but neither is an approved production bound. Two concurrent requests completed locally; capacity rejection and timeout handling are tested separately. Retain the values for target-equivalent evaluation. Measure peak container RSS under representative concurrent load before evaluating the 70% criterion.

### Earlier single-run observation

`mvn -B -Dtest=BrickExportAllocationEvidenceTest test` passed 1/1 with zero failures, errors or skips on the host JVM. For one synthetic 2,000-placement design, CSV produced 449 bytes in 1,251.079 ms with approximately 2,509,240 worker-allocated bytes. PDF produced 1,455,012 bytes in 1,531.244 ms with approximately 42,020,576 worker-allocated bytes. These are single-run observations including cold execution and do not establish a latency distribution or peak memory.

## Proposed owner disposition

These are recommendations for review, with no change to OD-07 or runtime configuration.

| Limit | Recommendation | Consequence |
|---|---|---|
| Placements | Retain 2,000 as the local candidate. | Bounds design complexity; larger designs would be rejected pending a new benchmark. |
| Completed artifact | Evaluate 10 MiB first; retain 50 MiB as an upper candidate for comparison. | The local maximum-placement samples fit within 10 MiB. A lower cap can reject other valid designs; broader catalogue/workload coverage is required before approval. |
| Generation time | Retain the 30-second candidate for target testing. | The local samples complete sooner. Tail latency and cooperative cancellation under load remain unverified. |
| Concurrent exports | Retain two slots per instance for evaluation. | Additional requests are rejected while occupied. Measure throughput and latency with other application work. |
| Peak memory | Retain the proposed 70% container RSS ceiling as a decision candidate. | Worker allocation cannot verify this ceiling. Measure actual container peak RSS with representative concurrent work before approving it. |

No target-equivalent environment, deployment memory budget, or owner-approved production limits are established by these observations.

## Request and pagination candidates — local evaluation

`RequestPayloadCandidateTest.measureRepresentativeValidRequests` serializes and checks representative inputs. The formatted Paper cube SAVE envelope was 259 UTF-8 bytes, the Book calculation request 226 bytes, and the Brick request with 2,000 connected unit placements 253,051 bytes. The test exercises Paper JSON decoding and cube solid generation, the Book calculation boundary, and Brick DTO parsing and derivation. All samples fall below both the proposed 1 MiB configuration and 2 MiB request thresholds. These samples do not prove a maximum over every legal input or transport-level rejection of oversized requests.

The disposable listing controller defaults to 20 and accepts at most 100. `CursorProjectListingPostgresIntegrationTest` exercises continuation at smaller page sizes, a 20-item limit parameter, and rejection of 101 and malformed limits. No target load measurement establishes the performance of 100-item pages.

Recommend retaining 20/100 and 2 MiB/1 MiB as evaluation candidates. Verify worst-case supported input, transport rejection before parsing, and target load before approving limits. Smaller limits may reject valid workflows; larger limits increase memory and processing exposure. These recommendations do not change runtime policy.

## Final sanctioned measurements — 2026-12-18

The final full run passed `BrickExportAllocationEvidenceTest` 4/4 and `RequestPayloadCandidateTest` 1/1. Three 2,000-placement CSV runs took 993.901 / 1,520.371 / 2,079.534 ms (min/median/max), with 1,670,128–1,670,208 worker-allocated bytes and 449 output bytes. PDF took 1,208.404 / 1,225.525 / 1,260.917 ms, with 38,848,504–39,627,448 worker-allocated bytes and 1,455,012 output bytes. Two concurrent PDF requests completed in 3,104.295 ms wall time. The process lifetime high-water mark was 504,940 KiB, including other tests. It cannot establish per-export peak RSS or the proposed container ceiling.

Representative Paper, Book and maximum-placement Brick request sizes were 259, 226 and 253,051 UTF-8 bytes. The sample checks are not worst-case payload proofs. All OD-07 numerical values remain candidates pending owner disposition and target-equivalent measurements.
