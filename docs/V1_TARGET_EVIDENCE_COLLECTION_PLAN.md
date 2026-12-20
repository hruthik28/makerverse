# V1 target evidence collection plan

## Current availability and variant evidence

The designated submission inboxes and approved local evidence inventory contain no new candidate records. No authorized representative target environment was identified. The existing disposable environment cannot establish actual ingress, custody, clock authority, hosted capacity or recovery objectives.

For capacity evidence, retain the verified capacity package and independently captured redacted variant traces. Generate the required variant catalog and validate the trace index with

```powershell
python -B ops/release-resolution/coverage.py cases
python -B ops/release-resolution/coverage.py validate --capacity <capacity-directory> --sha256 <independent-capacity-manifest-pin> --index <trace-directory>/index.json
```

The index contains `schemaVersion`, `capacityManifestSha256` and `traces` with a filename and SHA-256 for each trace. Each trace records the case ID, source and artifact identities, environment, run ID, observed time, status, parameters, assertion results and sample hash. The sample hash uses UTF-8 JSON with sorted keys and compact separators as implemented by `sample_hash`. Supply a distinct steady-state sample per case and repetition. Preserve the underlying authenticated observations. This check establishes structural coverage only and grants no authority.

## Authority and order

No target was contacted. An authorized isolated nonproduction environment, identified artifact and configuration, scoped execution reference, controlled evidence custody, approved time window and cleanup plan are prerequisites. Verify the actual environment and authority independently. Stop on unknown identity, production access, expired authorization, unsafe cleanup or missing controls. No credentials, key material, raw headers, user data or connection strings belong in evidence.

1. Verify the current source and artifact, environment isolation and authorization. Record UTC times and configuration fingerprints.
2. Collect ingress, custody, clock, security and deployment observations. Preserve failed attempts.
3. Collect representative workload and resource evidence, then record the separate OD-07 numerical decision.
4. Collect migration, backup, restore and rollback evidence in separately authorized empty destinations. Verify cleanup.
5. Submit each gate through the signed intake. Reevaluate resource comparison and OD-PAPER-05 after their dependencies pass.
6. Keep Paper activation and release separately authorized.

The [machine-readable plan](../ops/release-dependencies/plan.py) derives exact gate requirements, dependencies and required check IDs from the current registry and target validator. Generate it with `python -B ops/release-dependencies/plan.py`. It grants no execution authority.

## Collection matrix

| Gate | Authoritative observation and environment | Procedure and rejection |
| --- | --- | --- |
| resource-target | Representative isolated service, quota, workload, actual RSS, HTTP and database telemetry | Follow [OD-07 specification](V1_OD07_CAPACITY_SPECIFICATION.md) and [resource handoff](closure/resource.md). Run the authorized Linux collector below. Reject incomplete repetitions, invalid output or missing representative observations. |
| resource-policy-comparison | Authenticated resource manifest and approved OD-07 numerical decision | Run the comparison below with independently pinned trust policy. Reject exceeded limits or environment mismatch. |
| cursor-target | Managed key policy and database nonce, rotation, retained decryption and revocation observations | Follow [security handoff](closure/SECURITY_TARGET_HANDOFF.md). Record IDs and access roles only. Reject missing or fail-open key behavior. |
| clock-target | Trusted lineage and epoch authority, fencing, restart and unavailable-authority observations | Follow the security handoff. Reject clock regression, stale authority acceptance or unavailable authority failing open. |
| proxy-target | Actual ingress peers, trusted CIDRs, overwritten headers, denied direct path and correlated request | Use synthetic duplicate and spoofed headers in the isolated network. Reject trust of unapproved immediate peers or direct access. |
| security-target | Actual CSRF and outbox custody, authentication, session, reset, ownership, rate limit, redaction and findings disposition | Follow the security handoff and validate redacted evidence. Record image digest, package inventory, scanner version, scan timestamp, dependency findings and applicability. Reject unresolved required findings or missing behavior. |
| deployment-configuration | Intended image digest, redacted secret references, dependency health, ingress and clock | Validate redacted configuration and correlate actual observations. Reject missing references or mismatched artifact. |
| migration-target | Isolated database versions, reviewed migration catalog, backup integrity and application compatibility | Follow [recovery procedure](CROSS_CLUSTER_RECOVERY_PROCEDURE.md). Reject unreviewed ordering, incompatible application or invalid backup. |
| recovery-target | Separate empty destination, verified backup and restore, schema, data, privileges, monitoring, RPO/RTO and cleanup | Follow recovery procedure and validate manifest. Reject equal cluster fingerprints, failed checks or exceeded objectives. |
| rollback-target | Authorized isolated recovery and irreversible-operation review | Record backup and catalog hashes, rollback verification, objectives and cleanup. Reject unsupported rollback or missing irreversible review. |
| paper-owner | Private Paper criteria plus authenticated resource comparison, cursor and security evidence | Follow [Paper readiness](closure/PAPER_OWNER_REVIEW.md). Record criterion-level technical disposition only after prerequisites. Activation remains separately controlled. |

## Commands for authorized collection and offline validation

On the authorized isolated Linux host with JDK 21, Maven and cgroup v2, use a new evidence directory outside the source tree. References are controlled identifiers, not credentials.

```sh
python -B ops/readiness/collect_target_resource.py --target-equivalent \
  --environment-id ENV-ID --authorization-reference AUTH-REF --reviewer AUTHORITY-REF \
  --configuration-reference CONFIG-REF --workload-reference WORKLOAD-REF \
  --output /evidence/new-run --repetitions 2 --timeout-seconds 180
python -B ops/closure-resource/validate.py /evidence/new-run/manifest.json
```

The collector runs synthetic in-process exports. It cannot establish deployed HTTP capacity. Retain failed runs and confirm cleanup of positively identified test-owned resources.

For other gates, collect actual redacted observations using the authorized environmentâ€™s approved ingress, secret-store, database and telemetry interfaces. The recovery procedure defines backup and restore steps. The project deliberately supplies no arbitrary target connection or key-rotation command.

For runtime and dependency security, scan the exact authorized image digest and resolved build dependencies with the approved scanner in the isolated environment. Retain the SBOM, scan output, package versions, advisory references, reachability assessment and remediation or accepted disposition. Compare the deployed digest with the scanned digest. The [security audit](SECURITY_AUDIT.md) records the local image and build scans and their limits. A local scan cannot establish deployed exposure.

```powershell
pwsh -NoProfile -File ops/closure/Test-SecurityHandoff.ps1 -Directory <redacted-directory> -ExpectedEnvironmentId <approved-id>
pwsh -NoProfile -File ops/security/Test-RedactedSecurityConfiguration.ps1 -Path <redacted-config.json>
pwsh -NoProfile -File ops/recovery/Test-RecoveryEvidence.ps1 -ManifestPath <recovery-manifest.json>
python -B ops/readiness/verify_migrations.py
python -B ops/external-intake/inspect_submission.py <bundle-directory> --manifest-sha256 <independent-pin> --expected-environment <approved-id>
python -B ops/readiness/evaluate_resource_limits.py --manifest <resource-manifest> --limits <approved-limits> --trust-policy <policy> --trust-sha256 <independent-pin> --target-attestation <target-id> --limit-attestation <owner-id>
```

The target submission schema and exact required check IDs are in `ops/readiness/target_submission.py`. Bind every observation to the source, environment, authorization and UTC time, and attach redacted evidence by SHA-256. Stage only structurally valid bundles. The intake result is unauthenticated until the existing signed-evidence evaluator verifies authority against an independently pinned trust policy. Reject stale, future, mismatched, incomplete, unsigned or altered evidence. Preserve original submissions and failed attempts. Structural validation cannot establish the truth of an observation.
