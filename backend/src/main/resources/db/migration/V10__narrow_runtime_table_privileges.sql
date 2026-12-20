-- Remove table-level DML that the current runtime code does not use.
-- Keep the application role separate from the migration owner and preserve
-- append-only revision and SAVE receipt protections.
REVOKE ALL ON TABLE app_user, project, project_revision,
    auth_session, pre_auth_session, rate_limit_bucket,
    password_reset_token, email_verification_token, auth_email_outbox,
    paper_configuration, paper_stock_profile, paper_sheet_profile,
    project_operation_receipt, idempotency_record,
    database_clock_watermark, mutation_recovery_record, mutation_recovery_attempt
FROM PUBLIC, makerverse_app;

GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE app_user TO makerverse_app;
GRANT SELECT, INSERT, UPDATE ON TABLE project TO makerverse_app;
GRANT SELECT, INSERT ON TABLE project_revision TO makerverse_app;

GRANT SELECT, INSERT, UPDATE ON TABLE auth_session TO makerverse_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE pre_auth_session TO makerverse_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE rate_limit_bucket TO makerverse_app;
GRANT SELECT, INSERT, UPDATE ON TABLE password_reset_token TO makerverse_app;
GRANT SELECT, INSERT, UPDATE ON TABLE email_verification_token TO makerverse_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE auth_email_outbox TO makerverse_app;

GRANT SELECT, INSERT ON TABLE paper_configuration TO makerverse_app;
GRANT SELECT ON TABLE paper_stock_profile, paper_sheet_profile TO makerverse_app;
GRANT SELECT, INSERT ON TABLE project_operation_receipt TO makerverse_app;
GRANT SELECT, INSERT, DELETE ON TABLE idempotency_record TO makerverse_app;
GRANT SELECT ON TABLE database_clock_watermark TO makerverse_app;
GRANT SELECT, INSERT, UPDATE ON TABLE mutation_recovery_record, mutation_recovery_attempt TO makerverse_app;

GRANT EXECUTE ON FUNCTION advance_database_clock_watermark(UUID, UUID) TO makerverse_app;
