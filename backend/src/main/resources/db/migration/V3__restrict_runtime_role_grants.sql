-- Reconcile grants on fresh databases and retained volumes. The serving role may
-- change account/project rows, but revisions remain append-only and Flyway history
-- is writable/readable only by the migration role.
REVOKE ALL PRIVILEGES ON ALL TABLES IN SCHEMA public FROM PUBLIC, makerverse_app;
REVOKE ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public FROM PUBLIC, makerverse_app;

ALTER DEFAULT PRIVILEGES FOR ROLE makerverse_migrator IN SCHEMA public
    REVOKE ALL ON TABLES FROM PUBLIC;
ALTER DEFAULT PRIVILEGES FOR ROLE makerverse_migrator IN SCHEMA public
    REVOKE ALL ON TABLES FROM makerverse_app;
ALTER DEFAULT PRIVILEGES FOR ROLE makerverse_migrator IN SCHEMA public
    REVOKE ALL ON SEQUENCES FROM PUBLIC;
ALTER DEFAULT PRIVILEGES FOR ROLE makerverse_migrator IN SCHEMA public
    REVOKE ALL ON SEQUENCES FROM makerverse_app;

GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE app_user TO makerverse_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE project TO makerverse_app;
GRANT SELECT, INSERT ON TABLE project_revision TO makerverse_app;

-- Identity/session relations are added by V4, which grants only their required DML.

-- No application grant on flyway_schema_history: it is migration evidence.
