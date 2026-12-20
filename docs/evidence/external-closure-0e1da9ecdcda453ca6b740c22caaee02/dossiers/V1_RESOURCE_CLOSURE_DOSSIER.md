# V1 resource closure dossier

## Decision requested

**WP12 remains IN PROGRESS / NOT ACCEPTED. OD-07 remains evaluation only.** The owner is asked to decide the proposed bounds after reviewing representative target evidence. No target connection, target load, secret access, production configuration, deployment, or release is part of this dossier.

[OD-07 and the approval record](../OWNER_DECISIONS.md) authorize testing the proposed limits and require increasing a candidate that restricts approved V1 functionality. [OD-12](../OWNER_DECISIONS.md) accepts provisional digital tuples and defers production workload, concurrency and admission limits. [OD-26](../OWNER_DECISIONS.md) authorizes only the local/disposable Brick current-saved-revision PDF/CSV slice. [OD-27](../OWNER_DECISIONS.md) authorizes local/disposable Book saved workflow and PDF/SVG ZIP export, with Book-specific resource evaluation before downloads. Paper runtime/export remains subject to OD-PAPER-05 and separate activation authorization. None of these decisions grants production limits or release approval.

## Candidate disposition

| Candidate | Local observation and margin | Owner action |
|---|---|---|
| Project/revision pages 20 default / 100 maximum | Local controller tests cover continuation, 20 and rejection of 101 and malformed limits. No target 100-item latency or memory distribution. | Retain for evaluation, confirm all approved listing workflows and target load. |
| JSON body 2 MiB / studio configuration 1 MiB | Representative serialized Paper 259 B, Book 226 B, Brick 253,051 B. Against 1 MiB the respective margins are 1,048,317 B, 1,048,350 B and 795,525 B. Against 2 MiB they are 2,096,893 B, 2,096,926 B and 1,844,101 B. These are sample sizes, not worst-case bounds. | Confirm all supported inputs and rejection before JSON parsing, including proxy transport behavior. |
| Brick 2,000 placements | The local synthetic design contains 2,000 placements. Local parsing tests cover 2,000 accepted and 2,001 rejected. This does not establish the maximum for every catalogue or design. | Retain for evaluation; increase if an approved workflow needs more. |
| Completed artifact 50 MiB proposed; 10 MiB local Brick guard | CSV 449 B leaves 10,485,311 B below 10 MiB and 52,428,351 B below 50 MiB. PDF 1,455,012 B leaves 9,030,748 B and 50,973,788 B respectively. PDF uses 13.88% of 10 MiB. | Evaluate 10 MiB as a narrower Brick candidate and 50 MiB as the original proposal. Lower limits can reject legitimate artifacts; higher limits increase buffering risk. |
| Generation deadline 30 s | In the verified baseline, the largest sequential time was 3,746.972 ms and largest two-caller wall time was 3,385.214 ms. The larger observation leaves 26,253.028 ms to the candidate deadline. This is not tail latency or an individual request timeout measurement. | Retain for target testing; confirm cancellation and worker release under load. |
| Two concurrent exports per instance | Two local concurrent exports completed; a controlled occupied-slot test rejects the next request. | Retain for evaluation. Confirm cross-project isolation, queue/admission behavior and multi-instance topology under load. |
| Peak RSS below 70% of container memory | No target container RSS measurement exists. For illustration only, 70% of the local 1 GiB limit is approximately 751,619,277 B. Local cgroup sampled current is not container RSS. | Measure the agreed target accounting method and confirm the ceiling with the owner. |

The [resource evidence](../OD_07_LOCAL_RESOURCE_EVIDENCE.md) contains the request and pagination test context. The [WP12 backlog](../PHASE_7_IMPLEMENTATION_BACKLOG.md#wp12-brick-saved-revision-export-readiness) records the authorized slice and remaining criteria.

## Verified baseline measurements

The [raw measurements](../evidence/operational-readiness-2eefd6cb714b45f285acf1f58f93610c/resource-summary.json) and [resource log](../evidence/operational-readiness-2eefd6cb714b45f285acf1f58f93610c/resource-raw.log) contain two independent local invocations per format. Linux amd64 used a 1 GiB cgroup limit. Each invocation includes one sequential and two concurrent exports of a synthetic 2,000-placement Brick design.

| Metric | CSV range | PDF range |
|---|---|---|
| Output bytes | 449–449 | 1,455,012–1,455,012 |
| Sequential ms | 1,810.093–2,805.791 | 2,671.137–3,746.972 |
| Two-caller wall ms | 1,943.784–3,385.214 | 1,997.629–2,433.845 |
| Process CPU ns, combined | 7,900,000,000–12,860,000,000 | 12,940,000,000–13,360,000,000 |
| Sampled process peak RSS bytes | 104,722,432–117,714,944 | 159,019,008–168,017,920 |
| Sampled heap peak bytes | 14,627,768–15,379,280 | 31,022,216–32,338,184 |
| Sampled nonheap peak bytes | 20,945,792–21,594,664 | 22,211,088–22,412,056 |
| Sampled cgroup current peak bytes | 308,600,832–512,073,728 | 354,344,960–370,737,152 |

The largest sampled cgroup current was 512,073,728 B, 47.69% of 1 GiB, numerically 239,545,549 B below an illustrative 70% threshold. Cgroup current includes Maven, other processes and cache. It cannot establish the container RSS criterion. Sampling can miss peaks. Native snapshots and worker allocation were unavailable. CPU is combined across sequential and concurrent work. Artifact identities can differ across synthetic revisions. No target capacity or tail-latency claim follows.

## Failure behavior and evidence gaps

The [Brick service](../../backend/src/main/java/com/makerverse/platform/brick/BrickRevisionExportService.java) uses a two-worker synchronous admission boundary, a 30-second deadline and a 10 MiB completed-artifact guard. Occupied slots reject additional work. Timeout cancellation is cooperative. A serializer can allocate the complete representation before checking the final size. The [OD-26 controller](../../backend/src/main/java/com/makerverse/platform/brick/BrickSavedRevisionExportController.java) verifies ownership and the exact current revision before producing a complete response. Stale, unauthorized, blocked, oversized, timed-out and capacity-failed cases must fail safely without partial downloads, writes or leaked temporary resources. Existing tests exercise local boundary and failure paths; target behavior under load remains open.

Book resource bounds require separate evidence. Paper export/runtime remains gated. Shared export schemas, cross-studio workflows and package-wide acceptance require the applicable authorization and prerequisite decisions. The local Brick result does not establish these capabilities.

## Owner and environment handoff

1. Identify the responsible owner and authorized representative environment, its CPU quota, memory budget, JVM settings, deployment topology, proxy limits, catalogue/configuration identities and workload window. Record authorization and preserve source/image identities.
2. Run repeated, independently recorded representative and boundary workloads for each authorized format, including sequential, two concurrent and excess admission. Record latency distributions, output bytes and correctness, process RSS, heap/nonheap/GC, actual container RSS and cgroup usage separately. Include background work, database/thread contention, timeouts, cancellation and cleanup. Preserve failures and artifacts. The [target collection handoff](resource.md) describes the in-process collector and its limitations.
3. Ask the owner to approve, revise or reject each candidate with the measured evidence, including the 10 versus 50 MiB tradeoff, the deadline and per-instance concurrency, the RSS accounting definition and headroom, and pagination/body/placement bounds. Record effects on approved V1 workflows and any necessary increases. Obtain a separate disposition for remaining WP12 scope and any production authorization.

Until then, OD-07 values remain candidates, WP12 remains not accepted, and production activation and release remain unauthorized. This dossier records an evidence review only.
