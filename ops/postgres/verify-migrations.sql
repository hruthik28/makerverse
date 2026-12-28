-- Read-only history shape check after the Flyway migration runner has validated
-- checksums against the packaged migrations. This query does not replace Flyway.
BEGIN TRANSACTION READ ONLY;
DO $$
BEGIN
    IF (SELECT count(*) FROM public.flyway_schema_history) <> 21 THEN
        RAISE EXCEPTION 'Unexpected Flyway history row count';
    END IF;

    -- Installed rank defines application order. Checking the complete ordered
    -- sequence also rejects missing, duplicate, future and failed entries.
    IF EXISTS (
        SELECT 1
        FROM (
            SELECT version, type, script, checksum, success,
                   row_number() OVER (ORDER BY installed_rank) AS ordinal
            FROM public.flyway_schema_history
        ) AS history
        WHERE version IS DISTINCT FROM CAST(ordinal AS text)
           OR type IS DISTINCT FROM 'SQL'
           OR success IS DISTINCT FROM TRUE
           OR checksum IS NULL
           OR script IS NULL
           OR script !~ '^V[1-9][0-9]*__.+[.]sql$'
           OR split_part(script, '__', 1) IS DISTINCT FROM ('V' || version)
    ) THEN
        RAISE EXCEPTION 'Flyway history is incomplete, failed or out of order';
    END IF;
END $$;

-- Verify the application trigger functions have a fixed search path.
DO $$
DECLARE
    invalid_functions TEXT;
BEGIN
    SELECT string_agg(expected.name, ', ' ORDER BY expected.name)
    INTO invalid_functions
    FROM (VALUES
        ('validate_auth_email_outbox_token_expiry'),
        ('enforce_paper_revision_snapshot'),
        ('guard_mutation_recovery_record'),
        ('check_mutation_recovery_attempt_count'),
        ('guard_mutation_recovery_attempt'),
        ('guard_paper_save_idempotency_record'),
        ('guard_paper_profile_immutable'),
        ('guard_archived_project_write'),
        ('reject_brick_catalogue_release_mutation'),
        ('enforce_brick_revision_snapshot'),
        ('enforce_book_revision_snapshot')
    ) AS expected(name)
    WHERE NOT EXISTS (
        SELECT 1 FROM pg_catalog.pg_proc AS p
        JOIN pg_catalog.pg_namespace AS n ON n.oid = p.pronamespace
        WHERE n.nspname = 'public' AND p.proname = expected.name
          AND p.pronargs = 0 AND NOT p.prosecdef
          AND p.prorettype = 'pg_catalog.trigger'::regtype
          AND p.proconfig @> ARRAY['search_path=pg_catalog, public, pg_temp']
    );
    IF invalid_functions IS NOT NULL THEN
        RAISE EXCEPTION 'Trigger search path verification failed: %', invalid_functions;
    END IF;
END $$;
COMMIT;
