# Target evidence operator checklist

This checklist prepares authorized collection. It grants no target access. Stop before any target operation unless the environment owner supplies a scoped execution authorization. Use the [target collection procedures](V1_TARGET_COLLECTION_PROCEDURES.md) and the controlled environment runbooks for actual operations.

## Common preparation

1. Record the approved isolated environment ID, source and artifact digests, configuration and policy references, operator, reviewer, UTC window and authorization reference. Confirm isolation, synthetic data, rollback and retention. Stop if any identity or authority is uncertain.
2. Record each required check using the [target submission schema](../../ops/readiness/target-submission.schema.json) and [observation schema](../../ops/readiness/target-observation.schema.json). Capture expected and observed behavior, time, result and hashed redacted evidence. The [check inventory](../../ops/readiness/target_submission.py) includes cleanup for each gate.
3. Retain failed attempts and unresolved findings. Clean up only positively identified test resources under the approved procedure. Record cleanup and any remaining resources. A failed or missing required observation prevents acceptance.
4. Have the authorized reviewer check actual observations and sign the exact artifact list. The first signed target artifact is the target submission. Bind the environment, execution authorization, source, registry, verification time and expiry. Prepare the independently pinned trust and intake policies through the controlled channel.

## Required collection

| Gate | Operator observations and artifacts |
| --- | --- |
| clock-target | Record lineage and epoch authority, fencing, restart nonregression and unavailable-authority behavior. Attach the security handoff manifest and supporting redacted observations. Keep production fenced. |
| cursor-target | Record key identifiers and roles, rotation, revocation, retained decrypt, nonce uniqueness and clock authority. Attach the security manifest. Keep key material in its approved store. |
| proxy-target | Record reviewed immediate-peer ranges, spoofed and duplicate header handling, denied direct access and correlated ingress/application paths. Attach the security manifest. Use synthetic requests through the authorized isolated network. |
| security-target | Record authentication, session, reset, CSRF/Origin, ownership, rate limits, redaction, database privileges, key custody and rotation. Attach the security manifest and security review with findings and remediation disposition. |
| deployment-configuration | Attach redacted configuration and observations for artifact integrity, secret references, dependency health, proxy and clock. Record references without secret values. |
| resource-target | Record at least two independent CSV and PDF runs at concurrency one and two with 2,000 placements, correctness, fingerprints, timing, CPU, memory accounting and cleanup. Attach the resource manifest and its hashed files. Record deployed service behavior, saturation and cancellation separately. |
| recovery-target | Record distinct authorized cluster fingerprints, backup integrity, isolated restore, migration history, schema, data, ownership, privileges, RPO/RTO and cleanup. Attach the recovery manifest. Never overwrite an existing database. |
| migration-target | Attach migration and backup reports. Match the reviewed migration catalog and backup digest. Record application compatibility, irreversible-operation review and cleanup. Follow the authorized isolated migration procedure. |
| rollback-target | Attach recovery and rollback reports. Bind backup and migration catalog hashes, irreversible review, RPO/RTO, monitoring and cleanup. Stop if recovery objectives or identity checks fail. |

## Offline validation

These commands consume redacted files already collected by an authorized operator. Replace environment variables with approved local paths and identifiers. Run only the checks applicable to the submission.

```powershell
pwsh -NoProfile -File ops/closure/Test-SecurityHandoff.ps1 -Directory $EvidenceDirectory -ExpectedEnvironmentId $EnvironmentId
pwsh -NoProfile -File ops/security/Test-TargetSecurityEvidence.ps1 -ManifestPath $ManifestPath
pwsh -NoProfile -File ops/security/Test-RedactedSecurityConfiguration.ps1 -Path $ConfigPath
python -B ops/closure/validate-security-review.py $ReviewPath --environment $EnvironmentId
pwsh -NoProfile -File ops/recovery/Test-RecoveryEvidence.ps1 -ManifestPath $RecoveryManifest
python -B ops/readiness/verify_migrations.py
python -B ops/closure-resource/validate.py $ResourceManifest
```

The resource collector requires an explicitly approved isolated Linux host with JDK 21, Maven and cgroup v2. Its command is in the [collection procedures](V1_TARGET_COLLECTION_PROCEDURES.md). It measures in-process exports. The deployment operator must separately establish representative deployed-service behavior and actual container RSS. The collector records sampled cgroup memory, which includes other processes and cache. Missing metrics or target equivalence require further evidence.

After a separate OD-07 owner decision, compare the approved limits with the authenticated resource manifest using `ops/readiness/evaluate_resource_limits.py` and the pinned trust policy. Verify the full signed evidence through the closure watch. A validator exit of zero establishes structural consistency only. Retain failed outputs, investigate under the approved scope and submit a new version with its predecessor hash.
