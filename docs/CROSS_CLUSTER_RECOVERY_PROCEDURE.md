# Cross-cluster recovery evidence procedure

This procedure prepares evidence for WP13/WP14. It grants no access or deployment authority. The sanctioned runner now also exercises two distinct disposable PostgreSQL clusters, with the second cluster using tmpfs and no published ports. This does not establish target-environment recovery. The offline validator checks the submitted manifest's shape and declared results, not their truth.

## Prerequisites and stop conditions

Obtain explicit authorization for the source, isolated nonproduction destination, backup handling, operator and approved RPO/RTO. Record authorization and environment references in the controlled evidence store. Independently verify the destination's cluster identity and network isolation against the authorization before connecting. Stop if either identity is unknown, equal, production, or outside the authorized scope. Do not provide credentials, connection strings, dumps or user data to the manifest. Provisioning and target execution require separate authorization.

## Procedure for an authorized operator

1. Record source and destination cluster identities as SHA-256 fingerprints of independently verified stable cluster identifiers. Record the environment, PostgreSQL versions, migration version, approved objectives and start time. Establish the backup's recovery point from source evidence.
2. Take a consistent custom-format backup using the approved source connection. Record SHA-256 in controlled custody and verify it before and after transfer. Check archive readability. Stop on mismatch or unreadable archive.
3. Restore into a newly created, empty, isolated destination database. Never overwrite an existing database. Restore approved roles and grants through the authorized role procedure, without copying passwords. Use the existing schema signature and migration/data checks; examine constraint and index definitions with behavioral tests when deparsed definitions differ. Verify ownership and effective runtime privileges using the destination role. Record discrepancies and fail the exercise if any required check fails.
4. Measure elapsed recovery time and data loss relative to the recorded recovery point. Remove only the positively identified disposable destination and temporary backup under the authorized retention policy. Record cleanup and failures, including interrupted attempts. Keep evidence in controlled storage.
5. Prepare a manifest with the fields defined by `ops/recovery/Test-RecoveryEvidence.ps1`. Use references to underlying evidence and the approved objectives. Run the offline check below, then arrange formal review of actual evidence. Passing the validator alone does not establish recovery acceptance.

```powershell
.\ops\recovery\Test-RecoveryEvidence.ps1 -ManifestPath <approved-manifest-path>
.\ops\recovery\Test-RecoveryEvidence.Tests.ps1
```

The validator requires PowerShell 7.5 or newer. Its scope is `isolated-nonproduction`; it rejects missing/extra fields, duplicate properties, identical cluster fingerprints, failed checks and exceeded objectives. Synthetic tests do not connect to any database. No arbitrary target connection or restore is automated by this validator. Actual evidence, authorization and independently checked identities remain prerequisites. The local exercise is invoked through `.\frontend\scripts\test-e2e.ps1` only.


## Offline archive preflight

For an authorized operator holding a controlled local PostgreSQL custom archive,
record the expected SHA-256 independently and run

```powershell
python -B ops/recovery/verify_backup_archive.py --archive <local-archive> --sha256 <independently-recorded-sha256>
```

The local PostgreSQL `pg_restore` executable must be on PATH. This checks the
pinned bytes and catalogue readability without connecting to a database. It does
not establish backup provenance, a recovery point, restore success or approval.
The disposable synthetic restore test is opt-in with
`MAKERVERSE_TEST_OFFLINE_ARCHIVE_DOCKER=1` and
`python -B -m unittest discover -s ops/recovery -p 'test_*archive*.py' -v`.
It uses isolated network-disabled temporary PostgreSQL containers. Real recovery
still requires the custodian procedure above.
