# OD-07 numerical limits — decision preparation

## Current disposition

OD-07 remains pending. No representative authenticated measurements or approved numerical limits were found in the designated intake locations. The existing candidates below remain provisional. The [variant validator](../ops/release-resolution/coverage.py) identifies the missing format, pagination and private-studio observations needed to support a decision. Record actual measured limits and workflow consequences after authorized target evaluation.

**Status** Pending. OD-07 approved feasibility evaluation only. OD-12 deferred production capacity and admission limits. The current evidence establishes local behavior for tested samples and workloads. It does not establish a representative hosted envelope.

## Recommendation

Evaluate the candidate page limits of 20 default and 100 maximum, JSON body 2 MiB, studio configuration 1 MiB, and Brick 2,000 placements. Evaluate a 50 MiB completed export, 30-second deadline, two concurrent exports per instance and peak RSS below 70% of container memory. Assess the existing 10 MiB local Brick guard separately. Increase any candidate that excludes an approved workflow, then repeat the relevant measurements. Keep studio geometry rules and endpoint rate limits independent.

The [capacity specification](V1_OD07_CAPACITY_SPECIFICATION.md) defines proposed workload profiles, durations, resource accounting and local evidence limits. Obtain representative isolated measurements for maximum valid inputs, page traversal, concurrency, admission, timeout, correctness, memory and recovery. Match proxy and container limits to the intended configuration. The [target plan](V1_TARGET_EVIDENCE_COLLECTION_PLAN.md) defines intake and validation.

Lower caps reduce resource exposure but can reject supported work. Higher caps preserve headroom for designs and exports while increasing memory and availability risk. Deferral leaves production capacity and release blocked. The local 10 MiB guard is an evaluation choice and requires its own comparison with supported artifacts.

## Approval wording

The authorized decision source may complete the following record after representative evaluation.

> I approve OD-07 numerical limits for environment [identity], configuration [digest] and artifact [digest], based on authenticated evidence [hashes]. Page default and maximum are [values], body and configuration limits are [values], placement limit is [value], and export size, deadline, concurrency and peak memory limits are [values and accounting method]. The accepted workflow consequences and exceptions are [details]. Decision identity [reference], UTC timestamp [time], signature [reference].

Record approval through the existing signed-evidence intake. Compare approved limits with authenticated target measurements using `ops/readiness/evaluate_resource_limits.py`. The export comparison covers its recorded metrics. Pagination, request sizes, placement and proxy behavior also require the corresponding workload observations. This document grants no approval.
