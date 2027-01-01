-- Read-only snapshot for the isolated acceptance project. Verify project identity
-- independently before running. Counts are limited by the observer's visibility.
SELECT json_build_object(
    'observedAt', clock_timestamp(),
    'primary', NOT pg_is_in_recovery(),
    'migration', (SELECT max(version::int) FROM public.flyway_schema_history
                  WHERE success AND version ~ '^[0-9]+$'),
    'failedMigrations', (SELECT count(*) FROM public.flyway_schema_history WHERE NOT success),
    'clockPristine', (SELECT count(*) = 1 AND bool_and(lifecycle_state = 'FENCED'
        AND lineage_id IS NULL AND authority_epoch IS NULL AND watermark_at IS NULL
        AND transition_id IS NULL AND provisioning_evidence_ref IS NULL AND initialized_at IS NULL)
        FROM public.database_clock_watermark WHERE singleton),
    'runtimeRoleExists', EXISTS(SELECT 1 FROM pg_roles WHERE rolname = 'makerverse_acceptance_app' AND rolcanlogin),
    'runtimeClockRead', has_table_privilege('makerverse_acceptance_app', 'public.database_clock_watermark', 'SELECT'),
    'runtimeClockUpdate', has_table_privilege('makerverse_acceptance_app', 'public.database_clock_watermark', 'UPDATE'),
    'observerTls', (SELECT ssl FROM pg_stat_ssl WHERE pid = pg_backend_pid()),
    'runtimeSessions', (SELECT count(*) FROM pg_stat_activity WHERE datname = current_database()
        AND usename = 'makerverse_acceptance_app' AND backend_type = 'client backend'),
    'runtimeTlsSessions', (SELECT count(*) FROM pg_stat_activity a JOIN pg_stat_ssl s ON s.pid = a.pid
        WHERE a.datname = current_database() AND a.usename = 'makerverse_acceptance_app'
        AND s.ssl AND a.backend_type = 'client backend')
);
