-- The count cap complements V14 age expiry. Live SAVE replay receipts protect
-- their result revisions until expires_at is at or before trusted DB time.
CREATE INDEX project_revision_project_retention_idx
    ON project_revision (project_id, created_at, version);

CREATE FUNCTION prune_project_revisions_core(
    p_boundary TIMESTAMPTZ,
    p_batch_limit INTEGER,
    p_project_id UUID,
    p_include_age_expiry BOOLEAN
) RETURNS INTEGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
DECLARE
    trusted_boundary TIMESTAMPTZ;
    candidate RECORD;
    deleted_count INTEGER := 0;
BEGIN
    IF p_batch_limit IS NULL OR p_batch_limit < 1 OR p_batch_limit > 500 THEN
        RAISE EXCEPTION 'revision cleanup batch limit must be between 1 and 500'
            USING ERRCODE = '22023';
    END IF;
    IF p_boundary IS NULL OR p_include_age_expiry IS NULL
       OR (NOT p_include_age_expiry AND p_project_id IS NULL) THEN
        RAISE EXCEPTION 'revision cleanup requires a trusted boundary and target scope'
            USING ERRCODE = '22023';
    END IF;
    IF pg_is_in_recovery() THEN
        RAISE EXCEPTION 'revision cleanup requires a primary database' USING ERRCODE = '55000';
    END IF;
    SELECT watermark_at INTO trusted_boundary
      FROM public.database_clock_watermark
     WHERE singleton AND lifecycle_state='ACTIVE' AND watermark_at=p_boundary;
    IF trusted_boundary IS NULL THEN
        RAISE EXCEPTION 'revision cleanup boundary is not the active trusted watermark'
            USING ERRCODE = '55000';
    END IF;
    -- DatabaseClockWatermark holds the session fence across SAVE and cleanup.
    -- This xact lock also makes duplicate function calls safely skip.
    IF NOT pg_try_advisory_xact_lock(1297502802, 1381385036) THEN
        RETURN 0;
    END IF;

    FOR candidate IN
        WITH eligible AS MATERIALIZED (
            SELECT r.id, r.project_id, r.version, r.created_at,
                   (SELECT count(*) FROM public.project_revision all_revisions
                     WHERE all_revisions.project_id=r.project_id) AS project_count
              FROM public.project_revision r
              JOIN public.project p ON p.id=r.project_id AND p.owner_user_id=r.owner_user_id
             WHERE r.version <> p.current_version
               AND (p_project_id IS NULL OR r.project_id=p_project_id)
               AND NOT EXISTS (
                   SELECT 1 FROM public.idempotency_record i
                    WHERE i.result_revision_id=r.id AND i.expires_at>p_boundary
               )
        ), ranked AS (
            SELECT e.*, row_number() OVER (
                PARTITION BY e.project_id ORDER BY e.created_at, e.version, e.id
            ) AS eligible_rank
              FROM eligible e
        )
        SELECT r.id
          FROM public.project_revision r
          JOIN ranked x ON x.id=r.id
         WHERE (p_include_age_expiry AND x.created_at <= p_boundary - INTERVAL '8760 hours')
            OR x.eligible_rank <= GREATEST(x.project_count - 100, 0)
         ORDER BY x.created_at, x.project_id, x.version, x.id
         LIMIT p_batch_limit
         FOR UPDATE OF r SKIP LOCKED
    LOOP
        DELETE FROM public.project_revision WHERE id=candidate.id;
        IF FOUND THEN
            UPDATE public.mutation_recovery_record
               SET result_revision_state='PRUNED'
             WHERE result_revision_id=candidate.id
               AND state='COMMITTED' AND result_revision_state='AVAILABLE';
            deleted_count := deleted_count + 1;
        END IF;
    END LOOP;
    RETURN deleted_count;
END;
$$;

REVOKE ALL ON FUNCTION prune_project_revisions_core(TIMESTAMPTZ, INTEGER, UUID, BOOLEAN) FROM PUBLIC;

-- Preserve V14's scheduled entry point and make it enforce both approved
-- retention dimensions, choosing oldest eligible rows in bounded batches.
CREATE OR REPLACE FUNCTION cleanup_expired_project_revisions(p_boundary TIMESTAMPTZ, p_batch_limit INTEGER)
RETURNS INTEGER
LANGUAGE sql
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
    SELECT public.prune_project_revisions_core($1, $2, NULL, TRUE)
$$;

-- Called inside the same transaction that appends a SAVE revision.
CREATE FUNCTION enforce_project_revision_cap(p_boundary TIMESTAMPTZ, p_batch_limit INTEGER, p_project_id UUID)
RETURNS INTEGER
LANGUAGE sql
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
    SELECT public.prune_project_revisions_core($1, $2, $3, FALSE)
$$;

REVOKE ALL ON FUNCTION cleanup_expired_project_revisions(TIMESTAMPTZ, INTEGER) FROM PUBLIC;
REVOKE ALL ON FUNCTION enforce_project_revision_cap(TIMESTAMPTZ, INTEGER, UUID) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION cleanup_expired_project_revisions(TIMESTAMPTZ, INTEGER) TO makerverse_app;
GRANT EXECUTE ON FUNCTION enforce_project_revision_cap(TIMESTAMPTZ, INTEGER, UUID) TO makerverse_app;
