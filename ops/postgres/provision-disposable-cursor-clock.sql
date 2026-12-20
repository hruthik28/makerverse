SELECT set_config('makerverse.e2e.lineage', :'lineage', false);
SELECT set_config('makerverse.e2e.epoch', :'epoch', false);
SELECT set_config('makerverse.e2e.evidence', :'evidence', false);
DO $provision$
DECLARE control public.database_clock_watermark%ROWTYPE;
BEGIN
    SELECT * INTO control FROM public.database_clock_watermark WHERE singleton=TRUE FOR UPDATE;
    IF NOT FOUND THEN RAISE EXCEPTION 'disposable clock row is missing'; END IF;
    IF control.lifecycle_state='ACTIVE'
       AND control.lineage_id=current_setting('makerverse.e2e.lineage')::uuid
       AND control.authority_epoch=current_setting('makerverse.e2e.epoch')::uuid
       AND control.provisioning_evidence_ref=current_setting('makerverse.e2e.evidence') THEN
        RETURN;
    END IF;
    IF control.lifecycle_state <> 'FENCED' THEN
        RAISE EXCEPTION 'refusing to replace non-fenced or unrelated clock authority';
    END IF;
    UPDATE public.database_clock_watermark
       SET lifecycle_state='ACTIVE',
           lineage_id=current_setting('makerverse.e2e.lineage')::uuid,
           authority_epoch=current_setting('makerverse.e2e.epoch')::uuid,
           watermark_at=clock_timestamp(), transition_id=gen_random_uuid(),
           provisioning_evidence_ref=current_setting('makerverse.e2e.evidence'),
           initialized_at=clock_timestamp(), updated_at=clock_timestamp()
     WHERE singleton=TRUE;
END;
$provision$;
