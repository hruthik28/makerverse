-- Age cleanup is distinct from the per-project count cap. This function is
-- callable only after the application has advanced and fenced trusted DB time.
CREATE INDEX project_revision_retention_idx
    ON project_revision (created_at, project_id, version);

CREATE OR REPLACE FUNCTION guard_mutation_recovery_record() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    deletion_transition BOOLEAN;
    pruning_transition BOOLEAN;
BEGIN
    IF TG_OP = 'DELETE' THEN
        RAISE EXCEPTION 'mutation recovery evidence is retained' USING ERRCODE = '55000';
    END IF;
    IF ROW(NEW.intent_id, NEW.owner_user_id, NEW.kind, NEW.operation_id, NEW.request_id,
           NEW.project_id, NEW.source_project_id, NEW.route_scope, NEW.request_hash,
           NEW.not_after, NEW.created_at)
       IS DISTINCT FROM
       ROW(OLD.intent_id, OLD.owner_user_id, OLD.kind, OLD.operation_id, OLD.request_id,
           OLD.project_id, OLD.source_project_id, OLD.route_scope, OLD.request_hash,
           OLD.not_after, OLD.created_at) THEN
        RAISE EXCEPTION 'mutation intent identity is immutable' USING ERRCODE = '55000';
    END IF;
    IF NEW.attempt_count IS DISTINCT FROM OLD.attempt_count
       AND NOT (OLD.state='PREPARED' AND NEW.state='IN_PROGRESS' AND OLD.attempt_count=0 AND NEW.attempt_count=1) THEN
        RAISE EXCEPTION 'mutation attempt count is immutable after first admission' USING ERRCODE = '55000';
    END IF;
    deletion_transition := OLD.state='COMMITTED' AND NEW.state='COMMITTED'
        AND OLD.result_project_state='ACTIVE' AND NEW.result_project_state='DELETED'
        AND NEW.result_project_id IS NOT DISTINCT FROM OLD.result_project_id
        AND NEW.result_version IS NOT DISTINCT FROM OLD.result_version
        AND NEW.result_revision_id IS NOT DISTINCT FROM OLD.result_revision_id
        AND NEW.committed_at IS NOT DISTINCT FROM OLD.committed_at
        AND ((OLD.result_revision_state='AVAILABLE' AND NEW.result_revision_state='DELETED')
          OR (OLD.result_revision_state='PRUNED' AND NEW.result_revision_state='PRUNED'));
    pruning_transition := OLD.state='COMMITTED' AND NEW.state='COMMITTED'
        AND OLD.result_revision_state='AVAILABLE' AND NEW.result_revision_state='PRUNED'
        AND NEW.result_project_id IS NOT DISTINCT FROM OLD.result_project_id
        AND NEW.result_project_state IS NOT DISTINCT FROM OLD.result_project_state
        AND NEW.result_version IS NOT DISTINCT FROM OLD.result_version
        AND NEW.result_revision_id IS NOT DISTINCT FROM OLD.result_revision_id
        AND NEW.committed_at IS NOT DISTINCT FROM OLD.committed_at
        AND NOT EXISTS (SELECT 1 FROM public.project_revision r WHERE r.id=OLD.result_revision_id);
    IF ROW(NEW.result_project_id, NEW.result_project_state, NEW.result_version,
           NEW.result_revision_id, NEW.result_revision_state, NEW.committed_at)
       IS DISTINCT FROM
       ROW(OLD.result_project_id, OLD.result_project_state, OLD.result_version,
           OLD.result_revision_id, OLD.result_revision_state, OLD.committed_at)
       AND NOT (OLD.state IN ('IN_PROGRESS','OUTCOME_UNKNOWN') AND NEW.state='COMMITTED')
       AND NOT deletion_transition AND NOT pruning_transition THEN
        RAISE EXCEPTION 'mutation result evidence changes only on commit, deletion, or revision pruning'
            USING ERRCODE = '55000';
    END IF;
    IF NEW.state IS DISTINCT FROM OLD.state THEN
        IF NOT ((OLD.state = 'PREPARED' AND NEW.state IN ('IN_PROGRESS','CLOSED_NOT_COMMITTED'))
             OR (OLD.state = 'IN_PROGRESS' AND NEW.state IN ('OUTCOME_UNKNOWN','COMMITTED','CLOSED_NOT_COMMITTED'))
             OR (OLD.state = 'OUTCOME_UNKNOWN' AND NEW.state IN ('COMMITTED','CLOSED_NOT_COMMITTED'))) THEN
            RAISE EXCEPTION 'invalid mutation intent transition' USING ERRCODE = '55000';
        END IF;
        IF NEW.state_changed_at < OLD.state_changed_at THEN
            RAISE EXCEPTION 'state timestamp cannot regress' USING ERRCODE = '55000';
        END IF;
    ELSIF NEW.state_changed_at IS DISTINCT FROM OLD.state_changed_at THEN
        RAISE EXCEPTION 'state timestamp changes only with a state transition' USING ERRCODE = '55000';
    END IF;
    IF NEW.attempt_count <> (SELECT count(*) FROM mutation_recovery_attempt a WHERE a.intent_id=NEW.intent_id) THEN
        RAISE EXCEPTION 'mutation attempt count must match retained attempt evidence' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE FUNCTION cleanup_expired_project_revisions(p_boundary TIMESTAMPTZ, p_batch_limit INTEGER)
RETURNS INTEGER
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
    IF p_boundary IS NULL THEN
        RAISE EXCEPTION 'revision cleanup requires a trusted boundary' USING ERRCODE = '22023';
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
    -- Separate non-blocking job lock; the caller also holds the global clock
    -- session fence, which serializes cleanup with project writes.
    IF NOT pg_try_advisory_xact_lock(1297502802, 1381385036) THEN
        RETURN 0;
    END IF;

    FOR candidate IN
        SELECT r.id
          FROM public.project_revision r
          JOIN public.project p ON p.id=r.project_id AND p.owner_user_id=r.owner_user_id
         WHERE r.created_at <= p_boundary - INTERVAL '8760 hours'
           AND r.version <> p.current_version
           AND NOT EXISTS (
               SELECT 1 FROM public.idempotency_record i
                WHERE i.result_revision_id=r.id AND i.expires_at>p_boundary
           )
         ORDER BY r.created_at, r.project_id, r.version, r.id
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

REVOKE ALL ON FUNCTION cleanup_expired_project_revisions(TIMESTAMPTZ, INTEGER) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION cleanup_expired_project_revisions(TIMESTAMPTZ, INTEGER) TO makerverse_app;
