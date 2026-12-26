# OD-07 target-capacity preparation and security review

## Decision boundary

OD-07 remains BLOCKED. WP12 remains IN PROGRESS / NOT ACCEPTED. Production remains NO_GO. The [resource policy](PRODUCTION_RESOURCE_POLICY.md), [decision record](V1_OD07_DECISION_RECORD.md) and [capacity specification](V1_OD07_CAPACITY_SPECIFICATION.md) remain authoritative. No numerical limits or Paper activation are approved here.

## Workload and offline planning

The [workload](../ops/release-dependencies/workloads.json) proposes 20,000 projects, 32,000 revisions and two owner distributions. Two repetitions cover private Paper (2), Book (4), Brick (4), listing (8), session (8), CSV export (2), PDF export (2), Book export (2), mixed (16), and admission (3). These are proposed concurrency values. Mixed traffic is 30% listing, 25% session, 20% Book, 15% Brick and 10% private Paper. Warmup is 120 seconds, steady 900, burst 300 and soak 1,800. Admission uses warmup and burst only and expects 200 and 429. The plan contains 76 phase jobs in total and 42 variant cases per repetition. No workload values changed.

~~~sh
python -B ops/release-dependencies/target_capacity.py plan
~~~

The plan is informational and grants no execution authority. The [capacity validator](../ops/release-dependencies/capacity.py) checks coverage and computes nearest-rank percentiles. The [variant validator](../ops/release-resolution/coverage.py) checks case identities and assertions against distinct samples. The [retained export parser](../ops/readiness/collect_target_resource.py) verifies existing samples. Its target execution CLI is disabled. In-process samples cannot drive or establish deployed HTTP capacity.

## Execution is disabled

The earlier runner could execute an operator-supplied binary with inherited environment variables, unrestricted host access and unbounded output. The repository has no approved and independently validated target-access isolation integration. The run command now rejects execution before starting a process or reading operator inputs. No override is provided.

Future execution requires a separately reviewed design covering destination and permission enforcement, immutable collector and policy bytes, globally single-use authorization, separate private Paper permission, restricted process and filesystem access, bounded resources, cleanup and interruption. The owner must approve the environment and workload representativeness. The repository supplies no target endpoint, credentials, collector or infrastructure. Do not replace the execution guard with an unrestricted subprocess.

## Offline evidence verification

The verifier requires a clean committed checkout, a POSIX host with owner-only evidence directories and files, an independently obtained manifest pin and an independently pinned trust policy. Use private directories outside the checkout. Verification snapshots the bytes before replaying the existing validators. The command below is for an independently retained package and does not contact a target.

~~~sh
python -B ops/release-dependencies/target_capacity.py verify NEW_PRIVATE_DIRECTORY \
  --sha256 INDEPENDENT_MANIFEST_SHA256 --policy TRUST_POLICY_JSON \
  --policy-sha256 INDEPENDENT_POLICY_SHA256
~~~

The signed scope is a proposed offline contract. It binds schema version, action, execution ID, source commit and source-set identity, workload, environment, runner and collector hashes, environment ID and a separate private Paper authorization reference. The signature verifier checks the independently pinned policy and its referenced records. An execution ID and Paper reference in a signed record do not establish single-use execution or actual permission at a target. The future approved execution boundary must enforce those properties independently.

The private evidence package contains environment.json, preflight.json, status.json, throughput.json, manifest.json, capacity/, traces/ and payload/. The payload contains observations.jsonl, telemetry.json, traces.json and redacted UTF-8 raw files under raw/. The telemetry schema records versions, dataset seed, catalogue and scenario hashes, overhead and limitations references, phase request counts and elapsed seconds, database and queue peaks, heap and container peaks, recovery and cleanup flags and raw artifact hashes. The capacity report computes percentiles from supplied samples and throughput uses full request counts divided by elapsed seconds.

The verifier rejects unsafe paths, links, unexpected payload files, ambiguous names, oversized files, common secret patterns, altered artifact bytes and incomplete coverage. It limits the package to 512 MiB and individual files to 64 MiB. Retain failed attempts under controlled custody. Review all redaction independently. Never publish private evidence.

## Independent security review

The original execution path allowed authorization reuse, policy and executable substitution, inherited credentials and unrestricted subprocess output. Its output handling could follow substituted paths and accept misleading collector files. The revised code snapshots signed policy bytes and evidence for offline verification, rejects unsafe filesystem objects and common secret patterns, and disables target execution until an approved boundary exists.

Structural verification cannot establish that a collector ran, measured the declared target, used the stated units or truthfully asserted recovery and correctness. A malicious collector can fabricate a consistent package. Independent authenticated target attestation and the owner's numerical decision remain mandatory. Hashes establish integrity of the supplied bytes only.

For target intake, the retained export manifest must also record
`sourceIdentity`, `authorizationReference`, `artifactSha256` and
`configurationSha256`. The first two must match the signed target submission.
The target reviewer must independently establish the artifact and configuration
identities before signing the manifest reference. Structural validation alone
cannot establish that those identities describe the measured deployment.
The standalone historical structure check remains available for older records.
The target comparison requires approved duration, output-size and service-RSS
limits. Their values must come from the separately signed owner policy.
That policy must bind the same artifact and configuration digests as the
authenticated measurement manifest, as required by the OD-07 decision record.

| Severity | Original location and exploit condition | Disposition |
| --- | --- | --- |
| High | authorize and run accepted the same signed record repeatedly during its validity window. An operator could replay a costly collection. | Execution disabled. Single-use enforcement requires the approved execution boundary. |
| High | authorize and invoke read policy and executable paths separately from their hash checks. A writer able to replace those files could substitute bytes before use. | Policy verification uses pinned private snapshots. Executable invocation removed. |
| High | invoke inherited the caller environment and captured unbounded output. A malicious collector could read inherited credentials or exhaust memory. | Collector invocation removed. A future integration must isolate credentials and bound output and resources. |
| High | run and verify accepted collector-controlled paths and reread mutable files after hashing. A writer could redirect or substitute evidence. | Private POSIX verification, no-follow descriptor traversal, link rejection, size limits and byte snapshots added. |
| Medium | telemetry_check and the original preflight relied on declared observations and Paper permission. A malicious collector could fabricate a consistent report. | Structural results remain unauthenticated. Independent target attestation and separate Paper permission are required. |

The [CI workflow](../.github/workflows/ci.yml) runs target-capacity structural verification, execution-boundary synthetic tests and authorization/evidence protocol simulation. Successful hosted CI establishes only the offline structural and synthetic behavior tested. It does not establish actual VM or process isolation, durable distributed transaction or quorum guarantees, operational fencing at every enforcement point, trusted target execution or independent teardown, authenticated target telemetry or representative capacity measurements. OD-07 remains BLOCKED, WP12 remains NOT ACCEPTED and production remains NO_GO.

## Remaining measurements

The proposal lacks explicit variant cases for maximum valid and oversized ingress bodies, studio configuration boundaries, export deadlines, cancellation and size boundaries. Obtain separately authorized ingress and lifecycle observations, database execution plans, pool limits, queue and recovery timelines, generator overhead and infrastructure telemetry under independent custody. Compare authenticated measurements with separately approved limits using the existing resource-policy evaluator.

Local Docker export verification covers synthetic 2,000-placement in-process workloads. Sampled cgroup current includes other processes and may miss peaks. Native and worker allocation can be unavailable. Local measurements cannot establish hosted capacity.
