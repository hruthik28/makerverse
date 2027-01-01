-- Read-only prerequisite check. Does not establish authorization or session affinity.
\set ON_ERROR_STOP on
\ir preflight-readonly.sql
BEGIN READ ONLY;
SET LOCAL statement_timeout = '10s';
DO $check$
BEGIN
    IF pg_is_in_recovery() OR NOT EXISTS (
        SELECT 1 FROM public.database_clock_watermark WHERE singleton
          AND lifecycle_state = 'FENCED' AND lineage_id IS NULL AND authority_epoch IS NULL
          AND watermark_at IS NULL AND transition_id IS NULL
          AND provisioning_evidence_ref IS NULL AND initialized_at IS NULL
    ) THEN
        RAISE EXCEPTION 'clock is not pristine and fenced';
    END IF;
END;
$check$;
SELECT json_build_object('clockPreflight', 'PRISTINE_FENCED', 'primaryTime', clock_timestamp());
COMMIT;
