-- Read-only history shape check after the Flyway migration runner has validated
-- checksums against the packaged migrations. This query does not replace Flyway.
BEGIN TRANSACTION READ ONLY;
DO $$
BEGIN
    IF (SELECT count(*) FROM public.flyway_schema_history) <> 19 THEN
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
COMMIT;
