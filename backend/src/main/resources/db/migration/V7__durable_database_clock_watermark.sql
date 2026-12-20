-- Clock classification is fenced after migration.  Empty schema creation is not
-- provisioning evidence and must never silently initialize an eligibility clock.
CREATE TABLE database_clock_watermark (
    singleton BOOLEAN PRIMARY KEY DEFAULT TRUE CHECK (singleton),
    lifecycle_state VARCHAR NOT NULL DEFAULT 'FENCED'
        CHECK (lifecycle_state IN ('FENCED', 'ACTIVE', 'UNCERTAIN')),
    lineage_id UUID,
    authority_epoch UUID,
    watermark_at TIMESTAMPTZ,
    transition_id UUID,
    provisioning_evidence_ref VARCHAR,
    initialized_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    CHECK (
        (lifecycle_state = 'FENCED' AND lineage_id IS NULL AND authority_epoch IS NULL
            AND watermark_at IS NULL AND transition_id IS NULL
            AND provisioning_evidence_ref IS NULL AND initialized_at IS NULL)
        OR (lifecycle_state = 'ACTIVE' AND lineage_id IS NOT NULL AND authority_epoch IS NOT NULL
            AND watermark_at IS NOT NULL AND transition_id IS NOT NULL
            AND provisioning_evidence_ref IS NOT NULL AND length(btrim(provisioning_evidence_ref)) > 0
            AND initialized_at IS NOT NULL)
        OR (lifecycle_state = 'UNCERTAIN' AND lineage_id IS NOT NULL AND authority_epoch IS NOT NULL
            AND transition_id IS NOT NULL)
    )
);
INSERT INTO database_clock_watermark(singleton, lifecycle_state) VALUES (TRUE, 'FENCED');

-- A runtime connection can advance an already-provisioned lineage only.  The
-- function samples PostgreSQL primary time itself and returns no value while
-- the control row is fenced, missing, uncertain, or scoped to another epoch.
CREATE FUNCTION advance_database_clock_watermark(p_lineage_id UUID, p_authority_epoch UUID)
RETURNS TIMESTAMPTZ
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
DECLARE
    control database_clock_watermark%ROWTYPE;
    sampled_at TIMESTAMPTZ;
BEGIN
    IF pg_is_in_recovery() THEN
        RAISE EXCEPTION 'clock authority is not a primary' USING ERRCODE = '55000';
    END IF;
    SELECT * INTO control FROM public.database_clock_watermark
      WHERE singleton = TRUE FOR UPDATE;
    IF NOT FOUND OR control.lifecycle_state <> 'ACTIVE'
       OR control.lineage_id IS DISTINCT FROM p_lineage_id
       OR control.authority_epoch IS DISTINCT FROM p_authority_epoch THEN
        RAISE EXCEPTION 'clock authority is fenced' USING ERRCODE = '55000';
    END IF;
    sampled_at := clock_timestamp();
    UPDATE public.database_clock_watermark
       SET watermark_at = GREATEST(control.watermark_at, sampled_at),
           transition_id = gen_random_uuid(),
           updated_at = sampled_at
     WHERE singleton = TRUE;
    RETURN GREATEST(control.watermark_at, sampled_at);
END;
$$;

REVOKE ALL ON TABLE database_clock_watermark FROM PUBLIC, makerverse_app;
GRANT SELECT ON TABLE database_clock_watermark TO makerverse_app;
REVOKE ALL ON FUNCTION advance_database_clock_watermark(UUID, UUID) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION advance_database_clock_watermark(UUID, UUID) TO makerverse_app;
