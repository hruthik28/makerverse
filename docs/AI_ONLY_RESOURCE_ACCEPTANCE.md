# AI-only resource acceptance

## Scope

WP12 remains IN PROGRESS / NOT ACCEPTED. OD-07 authorizes evaluation of candidates. Representative target capacity and owner disposition remain outstanding. The [resource handoff](closure/resource.md) defines the target submission and validation procedure.

## Reproduction

Run `pwsh -NoProfile -File ops/closure-resource/Invoke-LocalResourceEvidence.ps1 -OutputDirectory .local/<new-run>` with the approved local Docker engine. The script uses read-only source mounts and a disposable 1 GiB Linux container. Each of two runs per format uses 2,000 synthetic placements, one sequential export and two concurrent exports. The shell tests exercise missing metrics, timeouts, interruption and cleanup.

Run `python -B ops/closure-resource/summarize-local.py <measurements.json>` to calculate minimum, median and maximum values. Reject missing required metrics and inconsistent catalogue identities. The [prior local measurements](evidence/blocker-resolution-20261219/linux-measurements.json) provide an example. Native memory snapshots and worker allocation were unavailable in those runs. Cgroup readings include other processes and cache. Sampling can miss peaks.

The test compares complete output bytes within each invocation. Synthetic project identities vary between invocations. The catalogue digest remains fixed. No local result establishes target capacity or approves the proposed 70% RSS ceiling.

## Final run

The [four measurements](evidence/ai-only-20261219/linux-measurements.json) passed in a 1 GiB Linux container. CSV sequential times were 933.624 and 955.318 ms, concurrent times 1000.885 and 1013.297 ms. PDF sequential times were 1212.908 and 1233.767 ms, concurrent times 1189.487 and 1199.547 ms. [Variability summary](evidence/ai-only-20261219/resource-summary.json) records min, median and max for each metric. Native snapshots and worker allocation were unavailable. The [raw log](evidence/ai-only-20261219/linux-resource.txt) records successful cleanup and failure-path tests.
