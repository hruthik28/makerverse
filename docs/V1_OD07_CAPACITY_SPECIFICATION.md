# OD-07 capacity test specification

## Decision boundary

[OD-07](OWNER_DECISIONS.md#od-07--api-pagination-and-resource-limits) authorizes feasibility evaluation. [OD-12](OWNER_DECISIONS.md) leaves production capacity open. The numerical values below are candidates. No production limit is approved by this specification.

| Limit | Local evidence | Decision and consequence |
| --- | --- | --- |
| Page default 20, maximum 100 | Local pagination boundary and continuation tests | Test 100-item first, middle and deep pages with two owner distributions. Smaller pages increase request volume. |
| JSON body 2 MiB, studio configuration 1 MiB | Representative serialized Paper 259 B, Book 226 B and Brick 253,051 B | Test maximum valid and oversized requests through the actual ingress. Sample sizes do not establish worst cases. Smaller bounds may reject valid work. |
| Brick 2,000 placements | Local 2,000 accepted and 2,001 rejected | Verify editing, validation and export at the boundary across catalogue combinations. Larger limits increase rendering and memory costs. |
| Export 50 MiB, 30 seconds, two per instance | Local Brick PDF 1,455,012 B and CSV 449 B; local guard 10 MiB | Evaluate 10 MiB separately. Measure artifact size, deadline, concurrent admission and recovery. Smaller limits can reject supported artifacts. |
| Peak RSS below 70% of container memory | Local JVM RSS and cgroup current are different measures | Collect actual service RSS and container limit. Establish accounting and headroom with representative background load. |

The local [resource dossier](closure/V1_RESOURCE_CLOSURE_DOSSIER.md) records Linux repetitions and limits. The [final closure report](V1_FINAL_21_GATE_CLOSURE_REPORT.md) records session and Book HTTP, servlet and database timing. The [residual report](V1_FINAL_RESIDUAL_DEFECT_REPORT.md) records rendering, query plans and export lifecycle. These observations cannot establish hosted capacity.

## Proposed isolated workload

The machine-readable [workload proposal](../ops/release-dependencies/workloads.json) specifies profiles and durations. Use at least 20,000 synthetic projects, 32,000 revisions and two owner distributions. Include first, middle and deep pages, both sort directions, concurrent edits and ownership denial. Record catalogue and configuration fingerprints. The Paper profile requires an already authorized private harness and grants no public runtime access.

Run each profile at its proposed concurrency, then verify the mixed workload against the recorded workload manifest. Proposed mix by request count is 30% listing, 25% session and shared project reads, 20% Book, 15% Brick and 10% private Paper. Run export and admission profiles separately and during a documented background workload. The aggregator checks the supplied operation counts within five percentage points of the proposal. It requires the proposed peak in-flight count in each phase.

Warm up for 120 seconds, measure steady state for 900 seconds, burst for 300 seconds and soak for 1,800 seconds. Repeat independently at least twice with distinct run IDs, recorded seeds and topology. The aggregator rejects overlapping repetition intervals for each profile and phase. Admission runs use controlled warmup and burst only. Stop on resource exhaustion, unexpected security behavior or authorization expiry. These durations and concurrency values are proposed test conditions and require confirmation of representativeness.

Capture request latency and status, database duration and execution plans, CPU interval utilization, service RSS, container limits and peak accounting, heap and nonheap, in-flight work, queue/admission behavior, output sizes, correctness, errors and cleanup. Retain raw redacted observations and telemetry references. The aggregator accepts request latency, CPU percentage, RSS, database duration, response bytes, status and in-flight counts. Retain the additional service and database observations as separate authenticated artifacts.

## Collection and validation

Prepare an environment JSON with the fields defined by `META` in [capacity.py](../ops/release-dependencies/capacity.py). Use controlled non-secret references and the current source, artifact and configuration identities. The window must contain every observation. The preflight checks shape and source identity. An authorized operator must independently establish isolation, authorization, representativeness and the current execution window before any load.

```powershell
python -B ops/release-dependencies/capacity.py preflight --config ops/release-dependencies/workloads.json --environment <environment.json>
python -B ops/release-dependencies/capacity.py report --config ops/release-dependencies/workloads.json --environment <environment.json> --observations <redacted.jsonl> --output <new-directory>
python -B ops/release-dependencies/capacity.py verify <new-directory> --sha256 <manifest-sha256>
```

The `collect` command accepts the same config, environment and output arguments and reads normalized JSONL from local standard input. The approved telemetry adapter supplies observations using the fields in `SAMPLE`. Unknown fields, invalid numbers, out-of-window times, missing coverage, incorrect source identity and incomplete profiles are rejected before output creation. Expected rejection statuses are counted separately from errors. Retain the original telemetry under controlled custody. The report records nearest-rank percentiles and hashes of the input bytes. It makes no authority or approval claim.

The [retained export parser](../ops/readiness/collect_target_resource.py) validates existing CSV and PDF samples at concurrency one and two with at least two repetitions. Target execution is disabled pending an independently reviewed boundary. Follow the [target collection plan](V1_TARGET_EVIDENCE_COLLECTION_PLAN.md) for its prerequisites. Its cgroup current values do not establish actual container RSS. Capture service RSS and deployed HTTP behavior separately.

Compare only authenticated target measurements with separately approved limits using `ops/readiness/evaluate_resource_limits.py`. Local fixtures and structural validation cannot satisfy resource-target or OD-07.

## Target collection preparation

Follow the [target collection runbook](OD_07_TARGET_CAPACITY_RUNBOOK.md) for the offline plan, evidence verification and execution restrictions. Target execution remains disabled pending an approved integration. The proposed workload and decision boundary remain unchanged.
