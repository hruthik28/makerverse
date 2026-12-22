# OD-07 offline capacity preparation

## Decision boundary

OD-07 remains BLOCKED, WP12 remains NOT ACCEPTED, target execution remains
DISABLED and production remains NO_GO. The existing [resource policy](PRODUCTION_RESOURCE_POLICY.md)
and [capacity specification](V1_OD07_CAPACITY_SPECIFICATION.md) retain their
proposed values. No new workload, numerical approval or target permission is
created by this preparation.

## Reproduce the offline inventory

From the repository root, using Python 3

```sh
python -B ops/release-dependencies/target_capacity.py plan
python -B ops/release-resolution/coverage.py cases
python -B ops/release-dependencies/capacity_boundaries.py
python -B -m unittest discover -s ops/release-dependencies -p 'test_*.py'
python -B -m unittest discover -s ops/release-resolution -p 'test_*.py'
```

The boundary inventory is deterministic for the current source identity. It
lists additional evidence needs identified by the target-capacity runbook,
including serialized body and studio configuration sizes around candidate
bounds, Brick placement boundaries, listing limits and export lifecycle cases.
It does not construct HTTP requests or certify that a valid payload exists at
each exact byte length. Studio payload validation and ingress limits may differ.
The existing workload and its 42 variant cases remain unchanged. The new
inventory is supplementary planning material and is not a substitute for
independently authenticated target observations.

The capacity validator rejects phase overlaps and out-of-order warmup and
measurement within each profile and repetition. Its checks establish structural
consistency only. Neither these checks nor the disabled runner can establish
actual authority, recovery or resource limits.

## Resource budget and evidence

The existing [resource dossier](closure/V1_RESOURCE_CLOSURE_DOSSIER.md)
documents local observations and the candidate margins. The proposed service
RSS ceiling is below 70% of the actual container memory limit. For illustration,
70% of 1 GiB is approximately 751,619,277 bytes. The historical sampled
cgroup current peak of 512,073,728 bytes includes other processes and cache.
It is neither service RSS nor proof of the proposed ceiling. Record the actual
service RSS, container limit and container accounting separately.

Retain the existing evaluation candidates of 20 default and 100 maximum
pagination, 2 MiB JSON, 1 MiB studio configuration, 2,000 Brick placements,
50 MiB completed export, 30 seconds and two concurrent exports per instance.
Evaluate the local 10 MiB Brick guard separately. The historical local PDF
sample of 1,455,012 bytes leaves 9,030,748 bytes to that guard. A single sample
does not establish maximum artifact size or tail latency. Smaller limits can
reject valid work. Increase candidates if approved workflows require it.

An engineering capacity proposal needs measured target CPU quota and
utilization, service and container memory, database pool and connection budgets,
queue depth, request latency percentiles, throughput, errors, and recovery.
Capture topology, dataset and catalogue identities, independent repetitions,
background load and generator overhead. Record export output correctness,
deadline cancellation and worker release, partial-output cleanup, admission
and subsequent recovery. Retain raw evidence with hashes under controlled
custody. Local synthetic results cannot provide a defensible numerical
production ceiling.

## Authorized operator handoff

The [target runbook](OD_07_TARGET_CAPACITY_RUNBOOK.md) describes the proposed
evidence contract and verification. Before any target load, obtain an
independently approved isolated execution boundary, representative environment
and execution window, workload approval, separate private Paper permission
where applicable, and authorized custody for evidence. The current runner
rejects execution unconditionally. No command in this document contacts a target.

After an approved execution integration exists, collect the representative
matrix and supplemental cases under the approved protocol. Preserve failures
and incomplete attempts. Verify source, artifact, configuration, policy and
raw evidence identities independently. The authorized owner must record
numerical decisions and workflow consequences before OD-07 can close.
The [decision record](V1_OD07_DECISION_RECORD.md) and separate WP12 acceptance
requirements remain controlling.
