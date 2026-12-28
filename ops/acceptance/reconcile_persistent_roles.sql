-- Run only as the authorized administrator of a verified dedicated acceptance database.
-- Roles must already exist. This script never creates roles or handles passwords.
\set ON_ERROR_STOP on
SELECT current_database() = 'makerverse_acceptance'
  AND :'confirm_database' = 'makerverse_acceptance'
  AND current_user NOT IN ('makerverse_app', 'makerverse_acceptance_app')
  AND current_user !~ '^makerverse_acceptance_app(_[a-z0-9]+)?$'
  AND EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'makerverse_app' AND NOT rolcanlogin
              AND NOT rolsuper AND NOT rolcreatedb AND NOT rolcreaterole AND NOT rolreplication AND NOT rolbypassrls)
  AND EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'makerverse_migrator'
              AND NOT rolsuper AND NOT rolcreatedb AND NOT rolcreaterole AND NOT rolreplication AND NOT rolbypassrls)
  AND NOT EXISTS (SELECT 1 FROM pg_roles r WHERE r.rolname <> 'makerverse_app'
                  AND pg_has_role('makerverse_app', r.oid, 'MEMBER'))
  AND NOT EXISTS (SELECT 1 FROM pg_shdepend d JOIN pg_roles r ON r.oid=d.refobjid
                  WHERE d.refclassid='pg_authid'::regclass AND r.rolname='makerverse_app'
                    AND d.deptype='o' AND (d.dbid=0 OR d.dbid=(SELECT oid FROM pg_database
                                                            WHERE datname=current_database())))
  AS acceptance_database_confirmed \gset
\if :acceptance_database_confirmed
BEGIN;
REVOKE ALL ON DATABASE makerverse_acceptance FROM PUBLIC;
REVOKE ALL ON DATABASE makerverse_acceptance FROM makerverse_app, makerverse_migrator;
GRANT CONNECT ON DATABASE makerverse_acceptance TO makerverse_app, makerverse_migrator;

REVOKE ALL ON SCHEMA public FROM PUBLIC, makerverse_app, makerverse_migrator;
GRANT USAGE ON SCHEMA public TO makerverse_app;
GRANT USAGE, CREATE ON SCHEMA public TO makerverse_migrator;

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

SELECT 'GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.app_user TO makerverse_app'
WHERE to_regclass('public.app_user') IS NOT NULL
\gexec
SELECT 'GRANT SELECT, INSERT, UPDATE ON TABLE public.project TO makerverse_app'
WHERE to_regclass('public.project') IS NOT NULL
\gexec
SELECT 'GRANT SELECT, INSERT ON TABLE public.project_revision TO makerverse_app'
WHERE to_regclass('public.project_revision') IS NOT NULL
\gexec
SELECT 'GRANT SELECT, INSERT ON TABLE public.paper_configuration TO makerverse_app'
WHERE to_regclass('public.paper_configuration') IS NOT NULL
\gexec
SELECT 'GRANT SELECT ON TABLE public.brick_catalogue_release TO makerverse_app'
WHERE to_regclass('public.brick_catalogue_release') IS NOT NULL
\gexec
SELECT 'GRANT SELECT, INSERT ON TABLE public.brick_configuration TO makerverse_app'
WHERE to_regclass('public.brick_configuration') IS NOT NULL
\gexec
SELECT 'GRANT SELECT, INSERT ON TABLE public.book_configuration TO makerverse_app'
WHERE to_regclass('public.book_configuration') IS NOT NULL
\gexec
SELECT 'GRANT SELECT ON TABLE public.paper_stock_profile, public.paper_sheet_profile TO makerverse_app'
WHERE to_regclass('public.paper_stock_profile') IS NOT NULL
  AND to_regclass('public.paper_sheet_profile') IS NOT NULL
\gexec
SELECT 'REVOKE UPDATE, DELETE ON TABLE public.project_operation_receipt FROM PUBLIC, makerverse_app'
WHERE to_regclass('public.project_operation_receipt') IS NOT NULL
\gexec
SELECT 'GRANT SELECT, INSERT ON TABLE public.project_operation_receipt TO makerverse_app'
WHERE to_regclass('public.project_operation_receipt') IS NOT NULL
\gexec
SELECT 'GRANT SELECT, INSERT, DELETE ON TABLE public.idempotency_record TO makerverse_app'
WHERE to_regclass('public.idempotency_record') IS NOT NULL
\gexec
SELECT 'GRANT SELECT ON TABLE public.database_clock_watermark TO makerverse_app'
WHERE to_regclass('public.database_clock_watermark') IS NOT NULL
\gexec
SELECT 'GRANT EXECUTE ON FUNCTION public.advance_database_clock_watermark(UUID, UUID) TO makerverse_app'
WHERE to_regprocedure('public.advance_database_clock_watermark(uuid,uuid)') IS NOT NULL
\gexec
SELECT 'REVOKE ALL ON FUNCTION public.cleanup_terminal_identity_records(INTEGER) FROM PUBLIC'
WHERE to_regprocedure('public.cleanup_terminal_identity_records(integer)') IS NOT NULL
\gexec
SELECT 'GRANT EXECUTE ON FUNCTION public.cleanup_terminal_identity_records(INTEGER) TO makerverse_app'
WHERE to_regprocedure('public.cleanup_terminal_identity_records(integer)') IS NOT NULL
\gexec
SELECT 'REVOKE ALL ON FUNCTION public.permanently_delete_owned_project(UUID, UUID, BIGINT, BOOLEAN) FROM PUBLIC'
WHERE to_regprocedure('public.permanently_delete_owned_project(uuid,uuid,bigint,boolean)') IS NOT NULL
\gexec
SELECT 'GRANT EXECUTE ON FUNCTION public.permanently_delete_owned_project(UUID, UUID, BIGINT, BOOLEAN) TO makerverse_app'
WHERE to_regprocedure('public.permanently_delete_owned_project(uuid,uuid,bigint,boolean)') IS NOT NULL
\gexec
SELECT 'REVOKE ALL ON FUNCTION public.cleanup_expired_project_operation_receipts(INTEGER) FROM PUBLIC'
WHERE to_regprocedure('public.cleanup_expired_project_operation_receipts(integer)') IS NOT NULL
\gexec
SELECT 'GRANT EXECUTE ON FUNCTION public.cleanup_expired_project_operation_receipts(INTEGER) TO makerverse_app'
WHERE to_regprocedure('public.cleanup_expired_project_operation_receipts(integer)') IS NOT NULL
\gexec
SELECT 'REVOKE ALL ON TABLE public.cursor_nonce_key_prefix FROM PUBLIC, makerverse_app'
WHERE to_regclass('public.cursor_nonce_key_prefix') IS NOT NULL
\gexec
SELECT 'REVOKE ALL ON SEQUENCE public.cursor_nonce_counter_seq FROM PUBLIC, makerverse_app'
WHERE to_regclass('public.cursor_nonce_counter_seq') IS NOT NULL
\gexec
SELECT 'REVOKE ALL ON FUNCTION public.allocate_cursor_nonce(TEXT, BYTEA) FROM PUBLIC'
WHERE to_regprocedure('public.allocate_cursor_nonce(text,bytea)') IS NOT NULL
\gexec
SELECT 'GRANT EXECUTE ON FUNCTION public.allocate_cursor_nonce(TEXT, BYTEA) TO makerverse_app'
WHERE to_regprocedure('public.allocate_cursor_nonce(text,bytea)') IS NOT NULL
\gexec
SELECT 'GRANT SELECT, INSERT, UPDATE ON TABLE public.mutation_recovery_record, public.mutation_recovery_attempt TO makerverse_app'
WHERE to_regclass('public.mutation_recovery_record') IS NOT NULL
  AND to_regclass('public.mutation_recovery_attempt') IS NOT NULL
\gexec
SELECT 'REVOKE UPDATE, INSERT, DELETE, TRUNCATE, REFERENCES, TRIGGER ON TABLE public.database_clock_watermark FROM makerverse_app'
WHERE to_regclass('public.database_clock_watermark') IS NOT NULL
\gexec
SELECT 'GRANT SELECT, INSERT, UPDATE ON TABLE public.auth_session TO makerverse_app'
WHERE to_regclass('public.auth_session') IS NOT NULL
\gexec
SELECT 'GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.pre_auth_session TO makerverse_app'
WHERE to_regclass('public.pre_auth_session') IS NOT NULL
\gexec
SELECT 'GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.rate_limit_bucket TO makerverse_app'
WHERE to_regclass('public.rate_limit_bucket') IS NOT NULL
\gexec
SELECT 'GRANT SELECT, INSERT, UPDATE ON TABLE public.password_reset_token TO makerverse_app'
WHERE to_regclass('public.password_reset_token') IS NOT NULL
\gexec
SELECT 'GRANT SELECT, INSERT, UPDATE ON TABLE public.email_verification_token TO makerverse_app'
WHERE to_regclass('public.email_verification_token') IS NOT NULL
\gexec
SELECT 'GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.auth_email_outbox TO makerverse_app'
WHERE to_regclass('public.auth_email_outbox') IS NOT NULL
\gexec

-- V21 collaboration tables may exist on retained acceptance databases.
SELECT 'GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.project_member TO makerverse_app'
WHERE to_regclass('public.project_member') IS NOT NULL
\gexec
SELECT 'GRANT SELECT, INSERT ON TABLE public.project_assistance TO makerverse_app'
WHERE to_regclass('public.project_assistance') IS NOT NULL
\gexec
SELECT 'GRANT SELECT, INSERT ON TABLE public.project_collaboration_audit TO makerverse_app'
WHERE to_regclass('public.project_collaboration_audit') IS NOT NULL
\gexec
SELECT 'GRANT SELECT, INSERT, UPDATE ON TABLE public.project_workflow TO makerverse_app'
WHERE to_regclass('public.project_workflow') IS NOT NULL
\gexec

COMMIT;
\else
SELECT 1 / 0 AS acceptance_database_identity_rejected;
\endif
