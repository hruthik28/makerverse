
-- Cover referencing columns for foreign-key checks and parent-row deletion.
CREATE INDEX auth_email_outbox_user_fk_idx ON auth_email_outbox(user_id);
CREATE INDEX auth_email_outbox_verification_fk_idx ON auth_email_outbox(verification_token_id, user_id);
CREATE INDEX auth_email_outbox_reset_fk_idx ON auth_email_outbox(password_reset_token_id, user_id);
CREATE INDEX book_configuration_revision_fk_idx ON book_configuration(revision_id, studio_type);
CREATE INDEX brick_configuration_revision_fk_idx ON brick_configuration(revision_id, studio_type);
CREATE INDEX brick_configuration_catalogue_fk_idx ON brick_configuration(catalogue_version, catalogue_release_id, catalogue_sha256);
CREATE INDEX idempotency_record_resource_fk_idx ON idempotency_record(resource_id, user_id);
CREATE INDEX idempotency_record_revision_fk_idx ON idempotency_record(result_revision_id, resource_id, user_id, result_version);
CREATE INDEX paper_configuration_revision_fk_idx ON paper_configuration(revision_id, studio_type);
CREATE INDEX paper_configuration_sheet_fk_idx ON paper_configuration(sheet_profile_code, sheet_profile_version);
CREATE INDEX paper_configuration_stock_fk_idx ON paper_configuration(stock_profile_code, stock_profile_version);
CREATE INDEX project_revision_owner_fk_idx ON project_revision(project_id, owner_user_id);
CREATE INDEX project_revision_studio_fk_idx ON project_revision(project_id, studio_type);
CREATE INDEX project_assistance_author_fk_idx ON project_assistance(author_id);
CREATE INDEX project_workflow_creator_fk_idx ON project_workflow(created_by);
CREATE INDEX project_collaboration_audit_project_fk_idx ON project_collaboration_audit(project_id);
CREATE INDEX project_collaboration_audit_actor_fk_idx ON project_collaboration_audit(actor_id);
