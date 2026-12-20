# Rollback and recovery

**Owner approval required.** Record current and candidate digests, migration versions, backup identity, recovery point and incident owner before deployment.

## Decision procedure

1. Stop further rollout when readiness, authentication, isolation, integrity or critical workflows fail. Restrict traffic if confidentiality or integrity is at risk. Capture timestamps and safe trace IDs.
2. Check whether the previous application supports the current schema. If compatibility is proven, request an authorized rollback to the previous immutable digest.
3. Verify readiness, authentication, isolation and affected workflows. Observe for at least 15 minutes and record the owner decision.
4. If compatibility is uncertain, stop writes and escalate. Do not run ad hoc down migrations or restore over the live database.

## Backup and restore

Use managed point-in-time recovery plus encrypted logical backups in separately controlled storage. Agree retention, deletion obligations, RPO and RTO with the owner. Verify backup age, checksum, access controls and restore success on a recurring schedule.

For an authorized logical backup, inject libpq connection settings through the approved secret manager. Use an encrypted restricted directory and a unique output path. For example

```sh
umask 077
pg_dump --format=custom --file="$APPROVED_BACKUP_PATH"
pg_restore --list "$APPROVED_BACKUP_PATH" > /dev/null
sha256sum "$APPROVED_BACKUP_PATH"
```

Store the checksum and artifact identity securely. A checksum alone does not establish recoverability. Restore to a newly created isolated database using the approved recovery identity and `pg_restore --exit-on-error`. Verify migration history, schema, row counts, effective runtime grants and required encryption keys. Adapt ownership and grants to the managed provider with DBA review. Never point a restore command at the live database.

Use [Cross-cluster recovery](CROSS_CLUSTER_RECOVERY_PROCEDURE.md) for evidence. Measure recovery time and the data-loss window. Obtain explicit cutover approval and reconcile writes after the recovery point. Retain the failed system and evidence according to incident policy.

## Incident checklist

- Assign an incident owner and establish the timeline.
- Stop deployments and protect affected data.
- Check readiness, database health, recent migration history and safe request IDs.
- Escalate suspected cross-owner disclosure as a security incident.
- Record the rollback or recovery decision, verification and follow-up actions.
