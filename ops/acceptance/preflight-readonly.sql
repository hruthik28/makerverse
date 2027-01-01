-- Read-only. Project identity must be independently verified in the provider console.
\set ON_ERROR_STOP on
BEGIN READ ONLY;
SET LOCAL statement_timeout = '10s';
SELECT set_config('makerverse.review.database', :'expected_database', true) AS ignored \gset
DO $check$
BEGIN
    IF length(btrim(current_setting('makerverse.review.database'))) = 0
       OR current_database() <> current_setting('makerverse.review.database')
       OR pg_is_in_recovery() THEN
        RAISE EXCEPTION 'unexpected database or replica';
    END IF;
    IF (SELECT max(version::integer) FROM public.flyway_schema_history
        WHERE success AND version ~ '^[0-9]+$') IS DISTINCT FROM 21
       OR EXISTS (SELECT 1 FROM public.flyway_schema_history WHERE NOT success) THEN
        RAISE EXCEPTION 'migration baseline mismatch';
    END IF;
    IF (SELECT count(*) FROM public.database_clock_watermark WHERE singleton) <> 1 THEN
        RAISE EXCEPTION 'clock singleton missing';
    END IF;
END;
$check$;
SELECT json_build_object(
    'observedAt', clock_timestamp(),
    'primary', NOT pg_is_in_recovery(),
    'migration', 21,
    'clockState', (SELECT lifecycle_state FROM public.database_clock_watermark WHERE singleton),
    'authorityUnset', (SELECT lineage_id IS NULL AND authority_epoch IS NULL
                       FROM public.database_clock_watermark WHERE singleton),
    'observerDatabaseTls', (SELECT ssl FROM pg_stat_ssl WHERE pid = pg_backend_pid()),
    'runtimeSessions', count(*),
    'runtimeDatabaseTls', count(*) FILTER (WHERE s.ssl IS TRUE),
    'runtimeDatabasePlaintext', count(*) FILTER (WHERE s.ssl IS FALSE),
    'runtimeTlsUnknown', count(*) FILTER (WHERE s.ssl IS NULL)
)
FROM pg_stat_activity a LEFT JOIN pg_stat_ssl s ON s.pid = a.pid
WHERE a.datname = current_database() AND a.usename = 'makerverse_acceptance_app'
  AND a.backend_type = 'client backend';
COMMIT;
