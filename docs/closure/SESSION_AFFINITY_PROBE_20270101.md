# Acceptance session-affinity probe

The custodian must independently verify the Supabase project, approved session
endpoint and TLS hostname, confirm the connection is not shared with another
environment, and authorize a bounded test window. The probe is not a backup,
SSL-enforcement operation, or clock provisioning command. It uses a random
session advisory lock, checks two independent connections over explicit
transaction boundaries, verifies contention and release, and closes both clients.
It performs no table writes. Session locks are still a live database operation
and require approval. Do not use a transaction-pool endpoint for application
writes. A failure can leave cleanup uncertain, particularly if routing changed.
Stop and have the custodian inspect the affected sessions and locks before retry.

Configure the named libpq service outside the repository with approved credentials
and trusted CA roots. Verify that the service has the approved session endpoint.
With the authorized hostname, database and approval reference supplied privately:

    python -B ops/acceptance/session_affinity.py --service makerverse_acceptance_custodian --host <verified-tls-hostname> --database <verified-database> --root-cert <absolute-approved-ca-path> --authorization-reference <approved-window-reference> --execute-authorized-probe

The command explicitly requires certificate and hostname verification and disables
GSS encryption negotiation so that TLS is used. The approval flag records operator
intent only and cannot authenticate an approval. Preserve only the redacted
result, the separate approval record, candidate identity, and execution window.
The probe checks the selected service connection path. Verify the actual deployed
application's JDBC peer certificate, runtime role, and session-affine behavior
separately. PostgreSQL-facing TLS and project SSL enforcement also require
independent evidence. Do not enable hosted writes from this result alone.

Local verification: python -B ops/acceptance/test_session_affinity_disposable.py
uses a pinned, network-disabled, temporary PostgreSQL container. This tests
distinct sessions, cross-transaction affinity, lock contention, release and
database mismatch rejection. It does not verify TLS or a hosted pooler.
