# OD-07 / WP12 target evidence handoff

**Status BLOCKED.** The owner has authorized evaluation of candidates only. Target execution requires an authorized representative environment and responsible environment operator. No target endpoint or credentials are supplied here.

## Preparation

Record the reviewed environment ID, hardware and CPU quota, memory limit, runtime/JDK and application image digest, configuration identity, background workload, catalogue digest, workload seed, and test window. Confirm that the deployment owner considers the environment representative. Use synthetic data only. Obtain authorization before executing any target load.

The existing `ops/measure-brick-export-memory.sh` measures a forked test JVM and is suitable for local comparison. It does not measure a deployed service or prove target equivalence. On an authorized isolated Linux test host, run the following from the repository root with JDK 21, Maven, cgroup v2 and GNU timeout.

```sh
sh ops/measure-brick-export-memory.Tests.sh
sh ops/measure-brick-export-memory.sh CSV
sh ops/measure-brick-export-memory.sh PDF
```

For target evidence, the environment operator must run equivalent workloads against the approved isolated target deployment using its actual service and container accounting. Exercise 2,000 placements, one sequential export and two concurrent exports per format, at least twice independently, with representative background work. Test saturation, timeout, output size boundaries and cancellation. Record wall time, CPU time, JVM RSS, heap and nonheap, container peak and cgroup usage separately. Include service process identity, sampling interval, other processes and cache accounting. Record output hashes, canonical revision/catalogue fingerprints and independent correctness comparisons. Verify cleanup of only test-owned resources. Repeat with representative Book workloads and request/listing boundaries as applicable to OD-07.

## Submission

Copy `resource-template.json` into a new evidence directory as `manifest.json`. Keep redacted artifacts beside it. Populate each run with `runId`, `format`, `placements`, `concurrency`, `durationMs`, `cpuMs`, `jvmRssBytes`, `heapBytes`, `nonHeapBytes`, `containerLimitBytes`, `containerPeakBytes`, `cgroupPeakBytes`, `artifactBytes`, `exitCode`, `cleanupVerified` and `correctnessVerified`. Each run also contains `output`, `measurement` and `correctness` objects with a relative `file` and lowercase SHA-256 `sha256`. Include at least two distinct runs for each format and concurrency of one and two. The measurement and correctness files must substantiate the reported values and fingerprint comparisons. Include sampling intervals, timeouts, failures, process identities and cleanup results in the measurement record. An unavailable metric blocks submission.

```powershell
python -B ops/closure-resource/validate.py <evidence-directory>/manifest.json
python -B -m unittest discover -s ops/closure-resource -p 'test_*.py'
```

Exit 0 verifies structure and artifact hashes only. Exit 1 rejects incomplete, changed or malformed submissions. Review the source evidence, environment equivalence, measurements and reviewer identity separately. Compare each observed duration to the 30-second candidate, output size to 10 MiB and 50 MiB candidates, concurrency to two slots, and actual container peak to the proposed 70% ceiling of the recorded limit. Report exceptions and measurement uncertainty. Owner disposition remains required. A structurally valid submission cannot approve limits or establish production capacity.

The measurement file is JSON containing the run's identity, workload, duration, CPU, memory, exit and cleanup fields with matching values, plus positive `samplingIntervalMs` and `timeoutSeconds`. The correctness JSON contains `verified`, `artifactSha256`, `revisionFingerprint` and `catalogueFingerprint`. Provide a distinct measurement file for each run. The output file must match `artifactBytes` and its hash. Record the independent correctness method and cleanup observations in the referenced evidence.

For the local Linux harness, run `sh ops/closure-resource/run-local-linux.sh` inside a disposable container with the repository mounted read-only at `/source`, JDK 21, Maven, procfs and cgroup v2. This executes two isolated invocations per format and removes its temporary workspace. It remains local evidence.

## Opt-in target-equivalent collection

An authorized environment operator can collect retained synthetic export files on an approved, isolated Linux environment with JDK 21, Maven, procfs, and a finite cgroup v2 memory limit. Use a new evidence directory outside the repository. Supply controlled, non-secret references for the approved environment, authorization, reviewer, configuration and workload.

```sh
python -B ops/readiness/collect_target_resource.py --target-equivalent \
  --environment-id ENV-ID --authorization-reference AUTH-REF --reviewer REVIEWER-ID \
  --configuration-reference CONFIG-REF --workload-reference WORKLOAD-REF \
  --output /evidence/new-run --repetitions 2 --timeout-seconds 180
python -B ops/closure-resource/validate.py /evidence/new-run/manifest.json
```

The collector runs each format and concurrency in a separate Maven test JVM, retains the generated file, checks concurrent byte equality, and independently checks CSV quantities or PDF framing, cross-reference and placement count. It records JVM process CPU time and 10 ms sampled RSS, heap, nonheap and cgroup memory. Both container and cgroup peak fields use the same sampled cgroup current value, including Maven and other processes in that cgroup. This is a sampled high-water estimate and may miss short peaks. The temporary source copy is removed before the manifest is written. Failed collections retain partial evidence and a failure note.

The workload exercises the in-process export service using a synthetic catalogue. It does not establish deployed HTTP, database, background workload, or production capacity behavior. Record those observations separately where required. The operator's explicit environment selection and independent signed target evidence remain necessary. OD-07 limits require separate owner approval.
