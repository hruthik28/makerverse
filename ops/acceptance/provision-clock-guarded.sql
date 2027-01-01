-- Custodian-only draft. Verify project identity and separate authorization first.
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
