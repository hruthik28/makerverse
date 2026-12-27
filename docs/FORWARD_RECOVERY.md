# Forward recovery and compatibility

The historically deployed source at `95f65f0bbefb419099b7d079649c5c4e2198ad48` contains the Book and Brick saved-revision routes. Their controllers and persistence beans are restricted to the disposable E2E profile. The candidate enables the production-studios profile with explicit feature flags. Consequently, a production-profile restart of the historical source returns 404 for these routes. Enabling the disposable profile in production would also enable unsafe test components and is not a recovery strategy.

The Flyway migration files are unchanged between the historical source and the candidate. Candidate writes use the existing project and revision tables. Book additionally uses the durable mutation coordinator and Brick has a corrected version comparison. Data surviving a restart does not establish that the historical application can serve it. The original deployed image digest has not been recovered.

## Recovery procedure

Forward recovery is a separately verified deployment of an immutable image that understands the candidate-written schema. Prefer a known-good recovery image with an independently tested fix when a candidate code defect caused the failure. Repeating the same image can recover an interrupted deployment or corrected configuration only. It cannot repair a defect in that image. Historical-artifact rollback remains a distinct, unproven gate.

1. Restore the protected application export into isolated PostgreSQL. Exercise clean and populated states, candidate writes and updates, restart, recovery reads and exports, migration compatibility, data integrity and interrupted deployment recovery. Retain the actual test output, image identities and snapshot checksum. Never delete candidate writes.
2. Publish the candidate and recovery through the protected candidate workflow. Verify both source revisions and immutable registry manifest digests, image labels, scan evidence and image availability. A local Docker image ID is not a registry manifest digest.
3. Record a bounded, attributable rehearsal receipt for the exact two published digests. The receipt schema and required checks are defined in `ops/ci/forward_recovery.py`. Obtain the SHA-256 pin through a protected independent evidence channel. A pin alone does not establish that a rehearsal happened.
4. Run the verifier with both workflow run IDs, source commits, image digests and the pinned receipt. It re-fetches GitHub workflow metadata and scan archives, checks the source is on main, validates their digests and binds the receipt to both artifacts. It checks the reviewed publication workflow and scanner Git blob identities and successful protected-environment verification. It performs no deployment and grants no authorization.
5. Before any deployment, obtain the existing scoped release and migration authorizations and verify target service identity, configuration and prior deployment. Use the protected deployment workflow only when all governing gates pass. Verify readiness, authenticated persistence and exports against the target. Preserve the failed deployment's writes and evidence. If the recovery image fails, stop and prepare a corrected immutable artifact.

The verifier cannot establish provider registry availability, the truth of a receipt, or release authorization by itself. Do not use locally generated image IDs or a self-issued receipt as published-artifact evidence. An unavailable or expired hosted artifact blocks verification. A verified forward recovery does not satisfy a policy requiring the exact historical artifact unless the governing authority explicitly changes that policy.

## Scope and constraints

The Render service remains the designated Git-backed Docker service. The protected transition adapter has not been exercised on that service. Runtime database role and client-to-pooler TLS require evidence from the actual application connection. No production mutation or transition is performed by the verifier. The existing encrypted application export excludes provider-managed schemas and configuration.

## Read-only forward-recovery mode

A separately verified image can run with `production,production-studios,forward-recovery`
as its active profiles, `MAKERVERSE_RECOVERY_READ_ONLY=true`, and
`MAKERVERSE_RECOVERY_READ_ONLY_ACK=read-only-forward-recovery`. The startup
guard rejects mismatched profiles, flags and acknowledgement. All existing
production database, TLS, origin and security checks still apply.

The HTTP filter admits only enumerated reads, authenticated Book/Brick export,
login and logout. Other operations fail closed with HTTP 503 after the normal
security checks. Scheduled account cleanup, mail dispatch and both project
retention jobs are disabled. This is business-domain read-only mode. Session,
CSRF and rate-limit operations still write security state. Database credentials
are not converted to a read-only database role. Disabling jobs delays retention
and email processing, which must be monitored when normal service resumes.

Use the mode only for an authorized recovery deployment. Verify authenticated
reads and exports, rejected mutations, readiness and preserved records. The
mode cannot repair an unsafe read path or a defective image. Exit through a
separately authorized deployment after write-path validation.
