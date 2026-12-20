# Operational readiness automation

The local campaign uses uniquely named disposable Compose resources. The runner checks the local Docker endpoint, validates ownership before volume removal and never prunes unrelated resources. The outage probe stops only the identified database container, checks liveness and readiness, and restarts it in a finally block.

## Preflight and health

`operations.py` validates the local configuration declaration, secret reference names, proxy trust ranges, clock fencing, disabled Paper runtime and the reviewed migration catalog. It checks migration order and hashes and reports SQL containing potentially irreversible operations. The disk reading is informational. Live verification requires the full successful regression record and log. No secret values are read by this validator.

The sanctioned regression exercises PostgreSQL connectivity, Flyway V1–V19, application compatibility, repeated migration, backup and restore, cross-cluster recovery failure paths, authenticated studio HTTP and browser workflows. The operational probe checks the live, ready and database endpoints before and after a controlled database outage. The app remains live while readiness reports failure.

SQL keyword detection is conservative and cannot prove rollback compatibility. The tested recovery route is disposable restore. Production rollback, recovery objectives and target configuration require separate authorized evidence.

## Failure coverage

The live database outage, PostgreSQL role connection limit and statement timeout probes exercise disposable components. The role is created with a random temporary credential and removed after the probe. Existing backup, cross-cluster, export interruption, trusted-clock, proxy and security tests run in the regression. The local automation tests include bounded quota, admission and timeout simulations. These simulations do not establish real host memory pressure, application connection-pool exhaustion or production dependency latency. Broker failure applies only where a broker is configured. No broker is introduced here.

## Resources

The Linux harness runs CSV and PDF with one sequential and two concurrent exports, 2,000 synthetic placements, and two to five repetitions. Set `-Repetitions`, `-TimeoutSeconds` and `-MemoryMiB` on the resource runner or `--repetitions`, `--measurement-timeout` and `--memory-mib` on the campaign. The resource runner accepts an approved locally installed immutable image ID. The pinned default provides JDK 21 and Maven. Raw records include CPU, RSS, heap, non-heap, cgroup usage, duration, output bytes and fingerprints. The summary calculates throughput from placement count and duration. Native snapshots and worker allocation may be unavailable. Synthetic workload size and concurrency follow the approved test contract.

The summary reports minimum, median and maximum. No proposed OD-07 limits are enforced as approved policy. Target execution and evidence requirements are in the [resource handoff](closure/resource.md). Target configuration, resources and recovery remain separate gates.

Use the authorized isolated Linux environment and the [resource handoff](closure/resource.md) to execute the target benchmark. After structural validation, `evaluate_resource_limits.py` compares target measurements only with independently pinned target and OD-07 owner attestations and their exact policy artifacts. Without these inputs it returns BLOCKED_OWNER_DECISION.

In an authorized isolated Linux benchmark environment with Python 3, JDK 21, Maven, procfs and cgroup v2, mount the repository read-only at `/source`. Run

```sh
python3 -B /source/ops/readiness/run_isolated_benchmark.py --environment-id "$APPROVED_ENVIRONMENT_ID" --authorization-reference "$APPROVED_AUTHORIZATION_REFERENCE" --output "$NEW_EVIDENCE_DIRECTORY" --repetitions 2
```

This produces instrumented raw measurements, a summary and an integrity index outside the source mount. The reference identifies an existing authorization and grants no access. The output remains unclassified target evidence. The current harness verifies export bytes during execution and records their hashes, but does not retain binary exports. A complete target submission therefore also requires authorized instrumentation that retains the output files and correctness evidence required by the target schema. The operator must record environment equivalence and obtain the controlled target attestation. Validate the resulting submission with `python -B ops/closure-resource/validate.py <manifest.json>`. The approved-policy comparison requires the separate attestations.

## Application failure probes

Probe version 3 uses a bounded disposable database lock and concurrent application requests to observe application pool exhaustion, readiness failure and recovery. A bounded 16 MiB tmpfs charge in the app container records cgroup usage and readiness before and after cleanup. These checks cover the measured local conditions. They do not establish host-wide pressure tolerance or target capacity. The live probe requires the sanctioned disposable regression.

The opt-in `collect_target_resource.py` collector retains export bytes and checks CSV quantities or PDF structure. Its in-process workload remains limited as described in the [resource handoff](closure/resource.md). The isolated benchmark and the target collector require separate environment identity and authorized execution.
