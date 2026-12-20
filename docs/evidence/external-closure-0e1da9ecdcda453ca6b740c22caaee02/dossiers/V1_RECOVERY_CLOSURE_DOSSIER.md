# V1 recovery, migration and deployment closure dossier

## Authority and evidence boundary

The approved Phase 7 scope permits local/disposable nonproduction verification. It does not authorize production deployment, irreversible changes on a target, or access to a target database. No target connection, credentials, approved recovery objectives or execution authorization are supplied by this dossier. The production clock remains fenced and Paper runtime remains disabled. See [owner decisions](../OWNER_DECISIONS.md), [release criteria](../RELEASE_CRITERIA.md) and [acceptance model](../V1_ACCEPTANCE_MODEL.md).

The local sanctioned runner exercises PostgreSQL migrations, same/cross-cluster restore and failure paths. Local evidence cannot establish target topology, recovery objectives, backup custody, target configuration or release authorization. The target gates remain blocked until the responsible authorized operator provides verified observations and a scoped signed attestation. A separate owner release decision is required.

## Local verification

Run from repository root with the approved local Docker engine available. Use a new output directory for each execution.

```powershell
python -B ops/readiness/verify_migrations.py
pwsh -NoProfile -File ops/recovery/Test-RecoveryEvidence.Tests.ps1
pwsh -NoProfile -File ops/verification/Invoke-CrossStudioRegression.ps1 -OutputDirectory .local/<new-run>
python -B ops/readiness/verify_migrations.py --run-record .local/<new-run>/run.json --log .local/<new-run>/regression.log
```

The catalog check compares ordered V1–V19 names and SHA-256 values against the reviewed catalog. The live verification requires the operational failure probes and matching source identity. The runner creates disposable resources only. Stop on failed preflight, unknown Docker endpoint, missing evidence, failed cleanup or source mismatch. Review potentially irreversible migrations listed by the catalog check. The offline recovery validator checks declared structure, distinct cluster fingerprints, timings, objectives and checks. It does not inspect a backup or authorize execution.

## Authorized isolated target procedure

1. Obtain execution authorization from the environment owner for named source and isolated nonproduction destination, operator, time window, backup custody and retention, approved RPO/RTO, monitoring and cleanup. Record the reference. Independently verify cluster identity and network isolation. Stop if unknown, identical, production or outside authorization. Use synthetic data.
2. Record database and application versions, source identity, reviewed migration catalog, configuration identity and secret references without secret values. Verify destination capacity, dependency health, proxy configuration and fenced clock. Check the deployment artifact digest and migration order against the authorized build.
3. Capture a consistent custom-format backup using the approved source connection. Record the recovery point, verify archive readability and SHA-256 before and after transfer. Keep backup content in controlled storage. Abort on integrity mismatch.
4. Restore only into a newly created empty isolated destination. Never overwrite an existing database. Recreate approved roles and grants without copying passwords. Compare migration history, schema, constraints, indexes, data digests, ownership and effective application privileges. Verify application compatibility and representative read/write behavior against synthetic data.
5. Review destructive or irreversible operations before any migration. Exercise upgrade and compatibility in isolation. For rollback, establish a verified restore point and test restoration into another empty authorized destination. Do not assume SQL migrations are reversible. Record failure scenarios and recovery behavior.
6. Measure elapsed recovery time and data loss against the authorized recovery point and objectives. Capture readiness/liveness, database health and monitoring observations. Remove only positively identified test-owned resources and temporary backups according to the authorized retention policy. Record cleanup and failed attempts.
7. Submit redacted observations and hashes for review. Any missing evidence, failure or incomplete cleanup leaves the corresponding gate blocked. Do not rerun against a different environment without authorization.

See [cross-cluster recovery](../CROSS_CLUSTER_RECOVERY_PROCEDURE.md) for the recovery procedure and [external closure](../V1_EXTERNAL_CLOSURE_PACKAGE.md) for controlled intake.

## Evidence and validation

| Gate | Required observations |
|---|---|
| recovery-target | backup-integrity, restore, migration-history, schema, data, ownership, privileges, rpo-rto, cleanup |
| migration-target | migration-order, migration-compatibility, backup-integrity, application-compatibility, irreversible-operations, cleanup |
| rollback-target | restore, rollback-readiness, irreversible-operations, rpo-rto, monitoring, cleanup |
| deployment-configuration | configuration, secret-references, dependency-health, proxy, clock, artifact-integrity, cleanup |

Use [target submission schema](../../ops/readiness/target-submission.schema.json) and [observation schema](../../ops/readiness/target-observation.schema.json). Each submission binds gate, environment, source identity, execution authorization, timestamp, cleanup and hashed observation attachments. Each observation records expected and actual results with underlying redacted evidence hashes.

Recovery attachment follows [template](recovery-template.json) and is validated with:

```powershell
pwsh -NoProfile -File ops/recovery/Test-RecoveryEvidence.ps1 -ManifestPath <approved-directory>/manifest.json
```

Migration submission requires `backup-report` and `migration-report` attachments. Backup report fields are schemaVersion, environmentId, sourceIdentity, authorizationReference, observedAt, backupSha256 and integrityVerified. Migration report contains the same identity, time and backup fields, plus migrations matching the reviewed catalog, applicationCompatible, irreversibleReviewed and cleanupVerified. Rollback additionally requires `rollback-report` with schemaVersion, environmentId, sourceIdentity, authorizationReference, observedAt, backupSha256, migrationCatalogSha256, irreversibleReviewed, rollbackVerified and cleanupVerified. The catalog digest is the SHA-256 of the reviewed catalog file. The precise checks are in [target submission validator](../../ops/readiness/target_submission.py). Deployment configuration requires a redacted configuration attachment. Keep all credentials and backup contents outside this repository.

Run the evaluator with the complete fresh local run, evidence record and independently pinned signed authority policy:

```powershell
python -B ops/readiness/evaluate.py --evidence <evidence.json> --local-run <run-record.json> --trust-policy <policy.json> --trust-sha256 <independently-obtained-digest> --output <new-directory>
```

The authority must establish the policy digest through a controlled channel and sign the scoped attestation using the approved key. A hash or locally generated policy cannot establish authority. Exit 1 indicates failed validation, 2 blocked, and 0 the recorded authorized release state. No deployment is performed. A failed check requires corrected evidence from an authorized exercise and a new review.
