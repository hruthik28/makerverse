BEGIN TRANSACTION READ ONLY;
DO $$
DECLARE
    missing_versions TEXT;
BEGIN
    SELECT string_agg(expected.version, ', ' ORDER BY expected.version)
    INTO missing_versions
    FROM (VALUES ('1'), ('2'), ('3'), ('4'), ('5'), ('6'), ('7'), ('8'), ('9'), ('10'), ('11'), ('12'), ('13'), ('14'), ('15'), ('16'), ('17'), ('18'), ('19'), ('20'), ('21')) AS expected(version)
    WHERE NOT EXISTS (
        SELECT 1
        FROM public.flyway_schema_history AS history
        WHERE history.version = expected.version
          AND history.success
    );

    IF missing_versions IS NOT NULL THEN
        RAISE EXCEPTION 'Required successful Flyway migrations are missing: %', missing_versions;
    END IF;
END $$;
COMMIT;
