-- Project deletion is exposed only through this tightly scoped function. The
-- runtime role receives no table DELETE or receipt UPDATE privilege.
CREATE OR REPLACE FUNCTION guard_mutation_recovery_record() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    deletion_transition BOOLEAN;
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
    IF ROW(NEW.result_project_id, NEW.result_project_state, NEW.result_version,
           NEW.result_revision_id, NEW.result_revision_state, NEW.committed_at)
       IS DISTINCT FROM
       ROW(OLD.result_project_id, OLD.result_project_state, OLD.result_version,
           OLD.result_revision_id, OLD.result_revision_state, OLD.committed_at)
       AND NOT (OLD.state IN ('IN_PROGRESS','OUTCOME_UNKNOWN') AND NEW.state='COMMITTED')
       AND NOT deletion_transition THEN
        RAISE EXCEPTION 'mutation result evidence changes only on commit or confirmed project deletion'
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

CREATE FUNCTION permanently_delete_owned_project(
    p_owner_id UUID,
    p_project_id UUID,
    p_expected_metadata_version BIGINT,
    p_confirm_permanently BOOLEAN
) RETURNS TABLE(outcome VARCHAR, current_metadata_version BIGINT)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
DECLARE
    locked_version BIGINT;
    deleted_at TIMESTAMPTZ;
    deleted_rows BIGINT;
BEGIN
    SELECT p.metadata_version INTO locked_version
      FROM public.project p
     WHERE p.id=p_project_id AND p.owner_user_id=p_owner_id
     FOR UPDATE;
    IF NOT FOUND THEN
        RETURN QUERY SELECT 'NOT_FOUND'::VARCHAR, NULL::BIGINT;
        RETURN;
    END IF;
    IF NOT p_confirm_permanently THEN
        RETURN QUERY SELECT 'CONFIRMATION_REQUIRED'::VARCHAR, locked_version;
        RETURN;
    END IF;
    IF p_expected_metadata_version < 1 OR locked_version <> p_expected_metadata_version THEN
        RETURN QUERY SELECT 'VERSION_CONFLICT'::VARCHAR, locked_version;
        RETURN;
    END IF;

    IF EXISTS (SELECT 1 FROM public.project_operation_receipt r
                WHERE r.owner_user_id=p_owner_id AND r.result_project_id=p_project_id
                  AND r.result_deleted_at IS NOT NULL)
       OR EXISTS (SELECT 1 FROM public.mutation_recovery_record m
                   WHERE m.owner_user_id=p_owner_id AND m.result_project_id=p_project_id
                     AND m.state='COMMITTED' AND m.result_project_state IS DISTINCT FROM 'ACTIVE') THEN
        RAISE EXCEPTION 'project deletion evidence is inconsistent' USING ERRCODE = '55000';
    END IF;

    -- Use one PostgreSQL timestamp for every retained receipt from this result.
    deleted_at := clock_timestamp();
    UPDATE public.project_operation_receipt r
       SET result_deleted_at=deleted_at, expires_at=deleted_at + INTERVAL '30 days'
     WHERE r.owner_user_id=p_owner_id AND r.result_project_id=p_project_id
       AND r.result_deleted_at IS NULL;

    UPDATE public.mutation_recovery_record m
       SET result_project_state='DELETED',
           result_revision_state=CASE WHEN m.result_revision_state='AVAILABLE' THEN 'DELETED'
                                      ELSE m.result_revision_state END
     WHERE m.owner_user_id=p_owner_id AND m.result_project_id=p_project_id
       AND m.state='COMMITTED' AND m.result_project_state='ACTIVE';

    DELETE FROM public.project p
     WHERE p.id=p_project_id AND p.owner_user_id=p_owner_id
       AND p.metadata_version=p_expected_metadata_version;
    GET DIAGNOSTICS deleted_rows = ROW_COUNT;
    IF deleted_rows <> 1 THEN
        RAISE EXCEPTION 'owned project changed during deletion' USING ERRCODE = '40001';
    END IF;
    RETURN QUERY SELECT 'DELETED'::VARCHAR, locked_version;
END;
$$;

CREATE FUNCTION cleanup_expired_project_operation_receipts(p_batch_limit INTEGER)
RETURNS INTEGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
DECLARE
    deleted_count INTEGER;
BEGIN
    IF p_batch_limit IS NULL OR p_batch_limit < 1 OR p_batch_limit > 500 THEN
        RAISE EXCEPTION 'cleanup batch limit must be between 1 and 500' USING ERRCODE = '22023';
    END IF;
    WITH expired AS MATERIALIZED (
        SELECT r.id FROM public.project_operation_receipt r
         WHERE r.result_deleted_at IS NOT NULL AND r.expires_at <= CURRENT_TIMESTAMP
         ORDER BY r.expires_at, r.id
         LIMIT p_batch_limit
         FOR UPDATE SKIP LOCKED
    ), removed AS (
        DELETE FROM public.project_operation_receipt r USING expired e
         WHERE r.id=e.id AND r.result_deleted_at IS NOT NULL AND r.expires_at <= CURRENT_TIMESTAMP
         RETURNING 1
    ) SELECT count(*)::INTEGER INTO deleted_count FROM removed;
    RETURN deleted_count;
END;
$$;

REVOKE ALL ON FUNCTION permanently_delete_owned_project(UUID, UUID, BIGINT, BOOLEAN) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION permanently_delete_owned_project(UUID, UUID, BIGINT, BOOLEAN) TO makerverse_app;
REVOKE ALL ON FUNCTION cleanup_expired_project_operation_receipts(INTEGER) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION cleanup_expired_project_operation_receipts(INTEGER) TO makerverse_app;

