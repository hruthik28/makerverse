-- V10 is already an applied migration. Reassert the runtime receipt boundary
-- forward-only: reads and receipt creation are permitted; mutation is not.
REVOKE UPDATE, DELETE ON TABLE project_operation_receipt FROM PUBLIC, makerverse_app;
GRANT SELECT, INSERT ON TABLE project_operation_receipt TO makerverse_app;
