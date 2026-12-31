# Acceptance clock and persistence provisioning

Production remains NO_GO. This handoff grants no authority to initialize the clock, enable writes, activate Paper, or change credentials. The isolated acceptance project is `hdvnatsdjsfchpffsyul`. Preserve its existing data and V21 schema.

## TLS topology

The PostgreSQL view describes the pooler-to-database leg. Supabase documents that this leg can be plaintext when project SSL enforcement is off even with `verify-full` on the client. The acceptance diagnostic inspects the existing JDBC socket for a valid TLS session and peer certificate alongside the validated verify-full configuration. This does not prove the project setting or encrypt the upstream leg. The authenticated acceptance dashboard showed enforcement off. The database custodian must approve any enforcement change and resulting client disconnection before it is made. See [Supabase's explanation](https://supabase.com/kb/troubleshooting/pg_stat_ssl-shows-ssl-false-when-connecting-via-the-connection-pooler-59edc3) and [SSL enforcement](https://supabase.com/docs/guides/platform/ssl-enforcement).

## Clock authority

The database migration deliberately creates a FENCED singleton. The runtime role can read it and execute `advance_database_clock_watermark(UUID, UUID)` but cannot initialize it. The application holds a PostgreSQL session advisory lock across durable boundary issuance and the business outcome. The primary must be within 100 ms of the application midpoint clock challenge. Transaction pooling cannot guarantee the required session lock ownership.

The acceptance database custodian must first establish a session-affine connection path, primary status, clock synchronization and measured skew, and demonstrate lock ownership across transactions and connection failure. The clock authority owner must authorize a unique lineage UUID, authority epoch UUID, provisioning transition UUID and durable provisioning-evidence reference for this specific database. Record the authority, approval scope, time, reviewed backup/recovery baseline and fencing procedure in the controlled evidence system. Do not derive these identities from application startup or copy them from another environment.

An independently authorized provisioning operator must prepare and review the one-time privileged transition from the expected FENCED row to ACTIVE, including the primary clock sample, watermark, initialized time, identities and evidence reference. Use a guarded transaction with a locked singleton and abort if the expected state differs. Preserve a redacted before/after record and the approval reference. The runtime login must retain only its existing grants. The disposable-test provisioning helper is not a hosted provisioning mechanism.

Before enabling writes, verify primary status, clock bound, session fencing, matching lineage/epoch, monotonic advancement and fail-closed behavior for mismatches, unavailable authority, uncertain outcomes and restarts. Recovery requires a separately authorized operator, preserved high-water evidence, exclusion of stale writers and a reviewed recovery transition. Never restore an older watermark as a live authority. Retain transition history in the controlled evidence system.

### Provisioning review checklist

1. The custodian independently verifies the dashboard project identity and session-pooler endpoint, certificate policy, current migration history and backup reference. Capture the approved execution window and operator identity in the controlled record.
2. Read `SELECT lifecycle_state, lineage_id IS NULL, authority_epoch IS NULL, watermark_at IS NULL, transition_id IS NULL FROM public.database_clock_watermark WHERE singleton`. Require exactly one FENCED row with all four null checks true. Check `SELECT pg_is_in_recovery(), clock_timestamp()` and the application midpoint skew independently.
3. The clock authority owner supplies the approved lineage, epoch, transition identity and evidence reference. The operator reviews the privileged transaction against V7, taking the same advisory fence as `DatabaseClockWatermark`, locking the singleton and comparing its expected state before initializing it. Abort on a missing row, replica, existing authority, invalid identifiers or absent evidence. Do not run the disposable provisioning script against this project.
4. After separate authorization and execution, capture the committed transition reference, primary and skew checks, effective runtime grants and a negative mismatch test. A second authorized session must demonstrate lock contention until release. Record restart and unavailable-authority outcomes. Keep IDs and evidence in the controlled system and stage only approved identifiers in the acceptance service.
5. If a transition or commit outcome is uncertain, stop writes and reconcile the durable row under custodian control. Preserve the high-water evidence and exclude stale writers before any separately reviewed recovery. No automatic retry of initialization is permitted.

### Privileged transition draft — unexecuted

This draft is for custodian review. It cannot establish project identity or authorization. The operator must independently verify the connection and approval before supplying `expected_database`, `lineage`, `epoch`, `transition` and `evidence` as psql variables. Use a separately authorized privileged session, never the runtime login. Do not run while writers are active. Review the draft before any authorized use. A network-disabled disposable PostgreSQL test passed the initial transition and rejected a repeated transition on 2026-12-31. No hosted transition was executed.

```sql
\set ON_ERROR_STOP on
BEGIN;
SELECT set_config('makerverse.review.database', :'expected_database', true),
       set_config('makerverse.review.lineage', :'lineage', true),
       set_config('makerverse.review.epoch', :'epoch', true),
       set_config('makerverse.review.transition', :'transition', true),
       set_config('makerverse.review.evidence', :'evidence', true) \gset
DO $review$
DECLARE
    control public.database_clock_watermark%ROWTYPE;
    sampled_at timestamptz;
BEGIN
    IF current_database() <> current_setting('makerverse.review.database')
       OR pg_is_in_recovery()
       OR length(btrim(current_setting('makerverse.review.evidence'))) = 0 THEN
        RAISE EXCEPTION 'provisioning precondition failed';
    END IF;
    IF NOT pg_try_advisory_xact_lock(1297502802, 1129074499) THEN
        RAISE EXCEPTION 'clock fence is held';
    END IF;
    SELECT * INTO STRICT control FROM public.database_clock_watermark
        WHERE singleton = TRUE FOR UPDATE;
    IF control.lifecycle_state <> 'FENCED' OR control.lineage_id IS NOT NULL
       OR control.authority_epoch IS NOT NULL OR control.watermark_at IS NOT NULL
       OR control.transition_id IS NOT NULL OR control.provisioning_evidence_ref IS NOT NULL
       OR control.initialized_at IS NOT NULL THEN
        RAISE EXCEPTION 'clock is not pristine and fenced';
    END IF;
    sampled_at := clock_timestamp();
    UPDATE public.database_clock_watermark SET lifecycle_state = 'ACTIVE',
        lineage_id = current_setting('makerverse.review.lineage')::uuid,
        authority_epoch = current_setting('makerverse.review.epoch')::uuid,
        transition_id = current_setting('makerverse.review.transition')::uuid,
        provisioning_evidence_ref = current_setting('makerverse.review.evidence'),
        watermark_at = sampled_at, initialized_at = sampled_at, updated_at = sampled_at
        WHERE singleton = TRUE AND lifecycle_state = 'FENCED';
    IF NOT FOUND THEN RAISE EXCEPTION 'clock transition did not occur'; END IF;
END;
$review$;
COMMIT;
```

After an uncertain commit, inspect the durable row and reconcile the approval record before taking further action. Do not rerun this draft to force success.

## Book and Brick acceptance

The acceptance owner must explicitly authorize the isolated service, candidate commit, Book/Brick-only mutation scope, controlled test accounts, test window, cleanup and evidence location. The deployment owner must confirm that the intended hosted profile and routing expose only this approved scope. Existing disposable-only controllers are not a hosted authorization. Implement or approve a narrowly scoped hosted route configuration before attempting writes. Keep Paper and cursor listing fenced until their separate gates pass.

After authorization, run registration and verification, login, save, logout, login and reopen, refresh, revision restoration, export and cross-account denial for both studios. Capture request status, redacted IDs, checksums, timestamps and deployed commit. Verify CSRF and origin enforcement and retain failure evidence. Do not use production accounts or send to unapproved recipients.

## Target security and operations

The deployment owner must supply reviewed immediate ingress peer ranges, canonical header sanitization and direct-access network policy. The security reviewer must correlate spoofed/duplicate-header and direct-path negative tests with the actual target. The key custodian supplies key IDs, access policy, revocation authority and authorized isolated rotation evidence without disclosing key material. Cursor listing remains closed until a real key-status authority and nonce, revocation and fail-closed evidence exist.

The operations owner must authorize a bounded target execution window and workload adapter, identify the immutable running service, source and image digest, and provide backup/recovery and rollback scope. Collect resource and deadline evidence against the approved OD-07 limits. Local probes and validators do not establish target capacity. The owner must separately decide OD-PAPER-05 after reviewing the complete matrix. No Paper activation is included.

## Email

The sender custodian must confirm the Mailjet plan and active individual sender in the provider console and designate a controlled recipient. The deployment operator may use existing Render secrets without reading their values. A provider acceptance response is not proof of mailbox receipt. Verify actual receipt and token redemption for registration and reset, keeping tokens and recipient details out of the evidence. If provider access or recipient authorization is missing, leave delivery pending.
