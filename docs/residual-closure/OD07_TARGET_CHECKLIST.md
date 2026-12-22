# OD-07 target measurement checklist

This is preparation for a separately authorized operator. Target execution is
disabled in `target_capacity.py`. No collector, endpoint, credentials or
infrastructure is supplied. OD-07 remains BLOCKED and WP12 NOT ACCEPTED.

## Before any collection

- Obtain the accountable authorization, isolated environment identity, approved
  time window, independent telemetry custody and representativeness decision.
  Record the real operator and authorization reference. Leave unavailable values
  unrecorded and stop if required evidence is missing.
- Record the full source commit, source-set SHA-256, immutable image digest,
  configuration and workload hashes, runtime and PostgreSQL versions, topology,
  instance CPU and memory limits, database tier, pool settings and network path.
- Verify destination enforcement, single-use authorization, fencing, revocation,
  independent teardown and private Paper permission. The architecture and
  protocol tests are synthetic. They do not establish an operational boundary.
  Stop until an independently approved boundary exists.
- Record UTC start and end, tool version, exact command, dataset seed and catalogue
  identity. Keep credentials and raw evidence in controlled custody.

## Proposed workload

Use the exact [workload file](../../ops/release-dependencies/workloads.json) and
[variant definitions](../../ops/release-resolution/coverage.py). These values
remain proposals. Record two independent, nonoverlapping repetitions using at
least 20,000 projects and 32,000 revisions across two owner distributions.

| Profile | Proposed concurrency | Coverage |
| --- | ---: | --- |
| Private Paper | 2 | Four families, fit and non-fit, PDF and SVG under separate private authorization |
| Book | 4 | Calculation and save, saddle stitch and pamphlet stitch |
| Brick | 4 | Edit and validate 2,000 placements |
| Listing | 8 | Updated, created and name sort, ascending and descending, first, middle and deep pages |
| Session | 8 | Authenticated sessions and owner isolation |
| Brick CSV, Brick PDF, Book export | 2 each | Separate authorized scenarios, output identity and content |
| Mixed | 16 | 30% listing, 25% session, 20% Book, 15% Brick, 10% private Paper |
| Admission | 3 | Controlled excess export requests with expected 200 and 429 |

Book export and private Paper scenarios require their own applicable authorization.
Do not expose a runtime to make a scenario pass. Record unavailable scenarios as
incomplete. The 42 variant cases apply to each repetition. The plan has 76 phase
jobs. Warm-up is 120 seconds with at least 10 samples. Steady is 900 seconds,
burst 300 seconds and soak 1,800 seconds with at least 100 samples each.
Admission uses warm-up and burst only. The structural validator requires at least
90% of the window span, no sample gap over one fifth of the phase duration,
the proposed peak concurrency and mixed proportions within five percentage
points. Report warm-up separately from measured phases.

## Measurements and acceptance

Record request status and correctness, latency p50/p95/p99, completed requests
divided by measured elapsed seconds, error counts and expected rejections.
Nearest-rank percentile uses sorted sample index `ceil(n * p / 100) - 1`.
Record CPU interval utilization, service RSS, container peak and limit, JVM heap
and nonheap, database query time, pool active/idle/waiting and connection peaks,
queue depth, output size, deadlines, cancellation, cleanup and recovery timing.
Measure database plans and actual ingress body limits separately. Record generator
overhead and sampling interval. A sampled peak can miss transient allocation.

The proposed limits include page default 20 and maximum 100, JSON 2 MiB,
studio configuration 1 MiB, Brick 2,000 placements, export 50 MiB and 30 seconds
with two concurrent exports per instance. Evaluate the existing local 10 MiB
Brick guard separately. Compare peak service RSS to container limit and assess
the proposed below-70% headroom with background load. No candidate is approved.

Use the [offline verifier](../../ops/release-dependencies/target_capacity.py) only
after authorized collection and with independently obtained manifest and trust
policy pins. Preserve failed or incomplete attempts under controlled custody.
Structural checks cannot authenticate telemetry or authorize execution. The
[comparison](../../ops/readiness/evaluate_resource_limits.py) requires separately
authenticated target and owner records bound to the source, registry and environment.
For each approved metric and run, a value greater than the approved limit is a
violation. Missing or invalid measurements reject the comparison. An owner must
make the numerical decision before any capacity ceiling is adopted.
