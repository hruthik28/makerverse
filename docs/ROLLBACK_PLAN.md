# Rollback plan

**Owner approval required.** Record the current and candidate image digests, migration versions, backup identifier, recovery point and on-call operator before each deployment.

## Triggers

Roll back or stop rollout when readiness fails repeatedly, authentication or owner isolation fails, a critical workflow or export fails, data integrity is uncertain, or errors and latency breach the approved operating limits. Proposed initial alerts are HTTP 5xx above 1% for five minutes or p95 latency above the owner-approved budget for five minutes. Calibrate thresholds and paging before launch. Treat any suspected cross-owner disclosure as a security incident immediately.

## Application rollback

1. Stop further deployments and capture the time, trace IDs and affected scope. Restrict traffic if integrity or confidentiality is at risk.
2. Check whether the previous image supports the migrated schema. Prefer reverting to the previous immutable digest through the approved deployment procedure when compatibility is proven.
3. Verify readiness, authentication, isolation and affected workflows. Watch logs and metrics for at least 15 minutes. Record the outcome and obtain owner approval before resuming normal traffic.

## Database recovery

Flyway migrations may be irreversible. Do not run ad hoc down migrations or restore over the live database. If application rollback is unsafe, stop writes and escalate to the incident owner. Determine the recovery point and data loss window. Restore to a new isolated database, reconcile approved roles, verify migration history, schema, data integrity and effective privileges, then obtain explicit approval for cutover. Reconcile writes after the recovery point under the incident plan. Rotate or restore required encryption key access securely.

Use [cross-cluster recovery](CROSS_CLUSTER_RECOVERY_PROCEDURE.md) for the evidence procedure. Record measured recovery time and data loss against approved RTO and RPO. Retain the failed system and evidence under the incident retention policy. Remove only positively identified disposable resources after authorization.

## Backup policy proposal

Enable managed point-in-time recovery and encrypted scheduled logical backups to a separately controlled location. Set retention, deletion obligations, region and access policy with the owner. Test isolated restoration before launch and on a recurring schedule. Verify checksums, schema, row counts and application-role access. A backup is accepted only after a successful restore exercise. Target RPO and RTO remain owner decisions.
