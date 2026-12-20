CREATE INDEX auth_session_terminal_retention_idx ON auth_session (
    LEAST(COALESCE(revoked_at, 'infinity'::TIMESTAMPTZ), idle_expires_at, absolute_expires_at), id
);
CREATE INDEX email_verification_terminal_retention_idx ON email_verification_token (
    LEAST(expires_at, COALESCE(used_at, 'infinity'::TIMESTAMPTZ),
          COALESCE(revoked_at, 'infinity'::TIMESTAMPTZ)), id
);
CREATE INDEX password_reset_terminal_retention_idx ON password_reset_token (
    LEAST(expires_at, COALESCE(used_at, 'infinity'::TIMESTAMPTZ),
          COALESCE(revoked_at, 'infinity'::TIMESTAMPTZ)), id
);

CREATE FUNCTION cleanup_terminal_identity_records(batch_limit INTEGER DEFAULT 100)
RETURNS TABLE (sessions_deleted INTEGER, pre_auth_deleted INTEGER,
               verification_tokens_deleted INTEGER, reset_tokens_deleted INTEGER)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = pg_catalog, public
AS $$
BEGIN
    IF batch_limit IS NULL OR batch_limit < 1 OR batch_limit > 500 THEN
        RAISE EXCEPTION 'identity cleanup batch limit is outside the permitted range'
            USING ERRCODE = '22023';
    END IF;

    RETURN QUERY
    WITH session_candidates AS MATERIALIZED (
        SELECT id FROM public.auth_session
         WHERE LEAST(COALESCE(revoked_at, 'infinity'::TIMESTAMPTZ), idle_expires_at, absolute_expires_at)
               <= CURRENT_TIMESTAMP - INTERVAL '30 days'
         ORDER BY LEAST(COALESCE(revoked_at, 'infinity'::TIMESTAMPTZ), idle_expires_at, absolute_expires_at), id
         LIMIT batch_limit FOR UPDATE SKIP LOCKED
    ), deleted_sessions AS (
        DELETE FROM public.auth_session AS target USING session_candidates AS candidate
         WHERE target.id = candidate.id RETURNING 1
    ), pre_auth_candidates AS MATERIALIZED (
        SELECT id FROM public.pre_auth_session
         WHERE expires_at <= CURRENT_TIMESTAMP - INTERVAL '24 hours'
         ORDER BY expires_at, id LIMIT batch_limit FOR UPDATE SKIP LOCKED
    ), deleted_pre_auth AS (
        DELETE FROM public.pre_auth_session AS target USING pre_auth_candidates AS candidate
         WHERE target.id = candidate.id RETURNING 1
    ), verification_candidates AS MATERIALIZED (
        SELECT id FROM public.email_verification_token
         WHERE LEAST(expires_at, COALESCE(used_at, 'infinity'::TIMESTAMPTZ),
                     COALESCE(revoked_at, 'infinity'::TIMESTAMPTZ))
               <= CURRENT_TIMESTAMP - INTERVAL '30 days'
         ORDER BY LEAST(expires_at, COALESCE(used_at, 'infinity'::TIMESTAMPTZ),
                        COALESCE(revoked_at, 'infinity'::TIMESTAMPTZ)), id
         LIMIT batch_limit FOR UPDATE SKIP LOCKED
    ), deleted_verification AS (
        DELETE FROM public.email_verification_token AS target USING verification_candidates AS candidate
         WHERE target.id = candidate.id RETURNING 1
    ), reset_candidates AS MATERIALIZED (
        SELECT id FROM public.password_reset_token
         WHERE LEAST(expires_at, COALESCE(used_at, 'infinity'::TIMESTAMPTZ),
                     COALESCE(revoked_at, 'infinity'::TIMESTAMPTZ))
               <= CURRENT_TIMESTAMP - INTERVAL '30 days'
         ORDER BY LEAST(expires_at, COALESCE(used_at, 'infinity'::TIMESTAMPTZ),
                        COALESCE(revoked_at, 'infinity'::TIMESTAMPTZ)), id
         LIMIT batch_limit FOR UPDATE SKIP LOCKED
    ), deleted_reset AS (
        DELETE FROM public.password_reset_token AS target USING reset_candidates AS candidate
         WHERE target.id = candidate.id RETURNING 1
    )
    SELECT (SELECT count(*)::INTEGER FROM deleted_sessions),
           (SELECT count(*)::INTEGER FROM deleted_pre_auth),
           (SELECT count(*)::INTEGER FROM deleted_verification),
           (SELECT count(*)::INTEGER FROM deleted_reset);
END;
$$;

REVOKE ALL ON FUNCTION cleanup_terminal_identity_records(INTEGER) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION cleanup_terminal_identity_records(INTEGER) TO makerverse_app;
