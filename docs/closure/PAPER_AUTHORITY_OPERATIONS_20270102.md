# Paper authority operations

This runbook is for the responsible authorities. No hosted operation is
authorized by this document. Paper remains disabled and production remains
NO_GO. Use the [protected intake checklist](PAPER_TRUST_ADMIN_EXECUTION_CHECKLIST_20270102.md)
for signed records and the [authority contracts](../../ops/readiness/authority-contracts.json)
for exact roles, scopes and required checks.

## Local preflight

From the reviewed checkout, run the following commands. Choose new output
files in an existing protected directory. These commands do not contact a
hosted service.

    python -B ops/readiness/audit_paper_history.py
    python -B ops/ci/audit_paper_git_objects.py
    python -B ops/readiness/authority_contracts.py
    pwsh -NoProfile -File ops/readiness/Invoke-SecurityVerification.ps1
    pwsh -NoProfile -File ops/readiness/Invoke-RecoveryVerification.ps1

The pinned manifest and current registry agree on the historical SHA-256.
The historical source-differences record describes a different current
source hash and a then-missing snapshot. The retained snapshot now matches
the pinned bytes. The signed custody or exception disposition must still
include a registry reconciliation reference. No reachable original-path
commit or execution association was established by the Git object audit.
Keep historical records unchanged. Object counts and reachable commits
depend on the local object store.

## Authority sequence

1. The security administrator independently provisions the managed policy
   fingerprint and reviewer-controlled host. The time authority supplies a
   fresh challenge-bound proof. Use the protected intake checklist. Stop
   on pin, signer, scope, time or journal failure.
2. The evidence custodian supplies original execution-to-source evidence
   and registry reconciliation for `paper-history`. Alternatively the
   product owner signs the formal exception with rationale, risk and
   compensating controls. The [provenance review](PAPER_PROVENANCE_REVIEW_20270101.md)
   describes the required binding. A matching blob alone is insufficient.
3. The database custodian verifies protected recovery before authorizing
   `acceptance-ssl`. The independent database verifier records client
   certificate/hostname validation, PostgreSQL-facing TLS and reconnection.
   The separate `acceptance-session-affinity` authorization and verification
   cover backend affinity, lock contention, clock skew and cleanup. Stop
   before any setting change without a scoped window and recovery approval.
4. For authorized read-only database observations, use the custodian's
   preconfigured libpq service with `sslmode=verify-full` and the approved CA.
   Confirm that service resolves to the acceptance project and intended
   runtime role before connecting. The following commands are instructions
   for that custodian only. Supply the service name without a connection
   string or password. Retain only approved redacted observations.

       $service = Read-Host 'Approved acceptance libpq service name'
       if ($service -cnotmatch '^[A-Za-z0-9_-]+$') { throw 'Invalid service name' }
       $env:PGSERVICE = $service
       psql -X -v ON_ERROR_STOP=1 -c "SELECT current_database(), current_user, pg_backend_pid();"
       if ($LASTEXITCODE -ne 0) { throw 'Identity check failed' }
       psql -X -v ON_ERROR_STOP=1 -c "SELECT a.pid, a.backend_type, s.ssl, s.version FROM pg_stat_activity a JOIN pg_stat_ssl s USING (pid) WHERE a.usename = current_user;"
       if ($LASTEXITCODE -ne 0) { throw 'TLS observation failed' }
       Remove-Item Env:PGSERVICE

   The first connection proves only the observed database identity. The
   second observes PostgreSQL-facing sessions visible to the role. Verify
   pooler client TLS and hostname validation separately using the actual
   application configuration and connection evidence. Empty results,
   insufficient visibility or unknown pooler mapping leave TLS unverified.
   For affinity use the approved session-affinity exercise and retain
   backend identity across a read-only transaction, contention and cleanup
   evidence. No SSL change is executed by these commands.
5. The clock authority signs lineage, epoch and transition under
   `clock-lineage-authorization`. The database custodian separately signs
   `clock-provisioning-authorization` after recovery, TLS and affinity pass.
   The authorized operator uses the guarded single-use procedure in the
   [recovery dossier](V1_RECOVERY_CLOSURE_DOSSIER.md) and
   [clock handoff](ACCEPTANCE_CLOCK_AND_PERSISTENCE_HANDOFF_20261231.md).
   Stop if identity, fencing, recovery or authorization differs. Never
   retry an uncertain committed transition without independent reconciliation.
6. The deployment security owner authorizes `cursor-target`. The independent
   key custodian verifies it using key identifiers and custody references only. Record active,
   decrypt-only, revoked, unavailable, stale/replayed, rotation/recovery,
   nonce uniqueness and clock-fence outcomes. Never provide key material.
7. The deployment security owner authorizes `proxy-target` and
   `security-target`. A distinct authorized identity in that role verifies
   candidate-bound ingress, direct-access, header, CSRF and ownership observations. The
   deployment security owner separately authorizes `resource-target`;
   the environment operator records bounded workload, cancellation,
   saturation and recovery observations against all ten OD-07 limits.
   The offline resource collector does not perform target execution.
8. The database custodian authorizes and independently verifies
   `recovery-target` and `migration-target` using distinct identities.
   The deployment owner authorizes `rollback-target` and the environment
   operator verifies it. The deployment owner separately authorizes and
   independently verifies `deployment-configuration` with actual image, source, migration,
   configuration and rollback binding. Stop on irreversible operations,
   restore mismatch, failed cleanup or missing authorization.
9. The product owner reviews every criterion in [Paper owner review](PAPER_OWNER_REVIEW.md)
   and signs `paper-owner` only when the required evidence supports it.
   The deployment owner separately authorizes `paper-activation` after all
   prerequisites pass, with exact routes, candidate, window, limits and
   rollback. Intake grants no activation or release permission.

## Receive and verify

The independent administrator runs the linked intake checklist, preserves
the signed originals and journal checkpoint, exports the journal-bound
candidate and runs the evaluator. Retain rejection reports and original
observation hashes. Review direct and dependency transitions separately.
Only genuine authenticated evidence can change a gate. A local pass,
prepared packet or successful structural validation establishes no target
or owner approval.
