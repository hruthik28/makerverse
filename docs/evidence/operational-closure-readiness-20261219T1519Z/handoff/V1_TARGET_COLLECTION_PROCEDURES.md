# V1 target evidence collection

No target environment has been accessed. These procedures require an authorized operator, a named isolated nonproduction environment, a scoped execution reference and a controlled evidence location. Record the build and source identity, configuration and policy versions, tool versions, UTC window, operator and reviewer references. Use synthetic data. Stop if identity, authorization, isolation or cleanup is uncertain.

## WP12 workload and capacity

Record CPU quota, container limit, JVM settings, topology, background workload, catalogue and configuration fingerprints. Confirm representativeness with the deployment owner. The [collector](../../ops/readiness/collect_target_resource.py) runs synthetic in-process exports on Linux with JDK 21, Maven, procfs and cgroup v2. It does not measure deployed HTTP or establish target capacity by itself.

On the authorized isolated host, use a new evidence directory outside the source tree. Replace each placeholder with an approved non-secret reference.

```sh
python -B ops/readiness/collect_target_resource.py --target-equivalent \
  --environment-id ENV-ID --authorization-reference AUTH-REF --reviewer REVIEWER-ID \
  --configuration-reference CONFIG-REF --workload-reference WORKLOAD-REF \
  --output /evidence/new-run --repetitions 2 --timeout-seconds 180
python -B ops/closure-resource/validate.py /evidence/new-run/manifest.json
```

Expect exit 0 and at least two independent runs per CSV and PDF format at concurrency one and two. Verify retained output hashes, quantities and PDF structure. Record CPU, latency, process RSS, heap, nonheap and cgroup usage. The collector samples memory and uses cgroup current for both container and cgroup fields. Collect actual container RSS separately where required. Record deployed HTTP, database contention, excess admission, timeout and worker recovery observations under the approved workload. Compare against owner-approved limits only after the separate OD-07 decision.

On failure retain partial outputs and the failure record. Confirm removal of the temporary source copy and test-owned processes. Retain evidence according to the approved custody policy.

## OR-05, OR-08 and trusted clock

For cursor and clock evidence, record key identifiers and access roles, rotation and revocation observations, retained decryption, nonce uniqueness, lineage and epoch authority, restart nonregression and fail-closed behavior when authority is unavailable. Keep key material in the approved secret store.

For proxy evidence, compare reviewed immediate-peer ranges with application trust settings. In the authorized isolated network, send synthetic duplicate and spoofed forwarded headers through ingress. Correlate redacted edge and application observations. Verify the edge overwrites incoming values and direct access from an untrusted client is denied.

For security evidence, record authentication, session, verification and reset, CSRF and Origin, ownership, rate limiting, database privileges, redaction and findings disposition. Record expected and observed behavior, timestamps and evidence hashes for each check. Use the [security handoff](SECURITY_TARGET_HANDOFF.md) and its templates.

```powershell
pwsh -NoProfile -File ops/closure/Test-SecurityHandoff.ps1 -Directory <redacted-directory> -ExpectedEnvironmentId <approved-id>
python -B ops/closure/validate-security-review.py <redacted-directory>/review.json --environment <approved-id>
```

Expect exit 0 for valid structure and hashes. An unresolved finding, mismatched environment, missing observation or failed control blocks acceptance. Remove only test-owned accounts and resources under the approved cleanup policy. Retain redacted correlation references and cleanup evidence.

## WP13 and WP14 recovery, migration and deployment

Obtain authorization for the source, isolated empty destination, backup custody, test window and RPO/RTO. Verify distinct cluster identities and reviewed migration ordering before any exercise. Never overwrite an existing database. Follow the [recovery procedure](../CROSS_CLUSTER_RECOVERY_PROCEDURE.md).

Record backup integrity, restore, migration history, schema, data, ownership, privileges, application compatibility, irreversible-operation review, monitoring and measured recovery objectives. For deployment configuration, record artifact digest, secret references without values, dependency health, proxy and clock configuration. For rollback, demonstrate recovery into a separate empty destination and record the catalog and backup hashes.

```powershell
pwsh -NoProfile -File ops/recovery/Test-RecoveryEvidence.ps1 -ManifestPath <redacted-directory>/manifest.json
pwsh -NoProfile -File ops/security/Test-RedactedSecurityConfiguration.ps1 -Path <redacted-directory>/redacted-config.json
python -B ops/readiness/verify_migrations.py
```

Expect exit 0 for valid evidence and the reviewed local catalog. These commands validate submitted records. They do not execute a target restore or migration. Retain failed attempts and verify cleanup of positively identified test resources. Stop on any integrity, identity, recovery objective or compatibility failure.

## Submission

Prepare one immutable redacted bundle per request. Include the required observations in the [request register](v1-external-intake-register.json). Use the [intake handoff](V1_EXTERNAL_INTAKE_HANDOFF.md) for staging and authenticated evaluation. No procedure grants target access or release authorization.
