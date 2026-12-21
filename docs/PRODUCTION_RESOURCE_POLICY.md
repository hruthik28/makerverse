# Resource policy proposal

## Decision boundary

OD-07 authorizes feasibility evaluation. OD-12 leaves production capacity open. The following values are candidates from the [capacity specification](V1_OD07_CAPACITY_SPECIFICATION.md) and [decision record](V1_OD07_DECISION_RECORD.md). Approval requires representative target evidence and a recorded owner decision.

| Candidate | Validation and consequences |
| --- | --- |
| Page default 20, maximum 100 | Test first, middle and deep pages in both directions for skewed and balanced owners. Smaller pages increase request volume. |
| JSON 2 MiB, studio configuration 1 MiB | Exercise valid maximum and oversize requests through the actual ingress. Lower limits can reject supported work. |
| Brick 2,000 placements | Test editing, validation and export at the boundary. Rendering measurements must include browser paint and interaction. |
| Export 50 MiB, 30 seconds, two concurrent per instance | Evaluate output size, admission, deadlines and recovery. Compare the existing 10 MiB local Brick guard separately. |
| Peak RSS below 70% of container memory | Measure service RSS and container accounting separately with background load. Additional headroom reduces available capacity. |

## Reproducible scenarios

The [workload proposal](../ops/release-dependencies/workloads.json) specifies concurrency, repetitions, warmup, steady, burst and soak phases. Its proposed dataset has 20,000 projects and 32,000 revisions across two owner distributions. It includes listing, sessions, Book, Brick, private Paper, separate exports, mixed traffic and controlled admission. The [variant validator](../ops/release-resolution/coverage.py) checks finer-grained coverage. These are proposed conditions, not approved capacity.

The [residual database fixture](../ops/residual-verification/database.py) exercises pagination and query plans against disposable PostgreSQL. The private `PaperLocalWorkloadTest` and `BookExportWorkloadTest` exercise deterministic digital calculations and export sizes without enabling public runtimes. Run them from `backend` with `mvn -B -Dtest=PaperLocalWorkloadTest,BookExportWorkloadTest,BrickRevisionExportServiceTest test`. Run `node scripts/benchmark-brick-edit.mjs` from `frontend` for scene computation at 10–2,000 placements. It excludes DOM and paint.

Use the [capacity validator](../ops/release-dependencies/capacity.py) only with authorized, independently collected observations. Record topology, source and artifact identity, dataset seed, per-operation latency and status, CPU, RSS, heap, container limits, database time, output sizes, admission and cleanup. Stop on unexpected security behavior or resource exhaustion. Repeat runs independently. The [target plan](V1_TARGET_EVIDENCE_COLLECTION_PLAN.md) governs collection and signed intake.

## Local observations

The [campaign report](PRODUCTION_CLOSURE_REPORT.md) records current local observations. The [historical residual report](V1_FINAL_RESIDUAL_DEFECT_REPORT.md) records database plans, rendering and interrupted exports for its own source identity. Neither establishes a hosted envelope. Full mixed-load, concurrent export and soak measurements on the target remain outstanding.

The [target collection runbook](OD_07_TARGET_CAPACITY_RUNBOOK.md) describes offline verification and the unresolved execution boundary. OD-07 remains pending.
