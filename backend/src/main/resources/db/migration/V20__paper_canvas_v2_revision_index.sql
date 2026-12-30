-- Paper Canvas V2 uses the existing immutable project_revision envelope and
-- paper_configuration subtype marker. This migration only constrains the
-- version discriminator and adds the owner-scoped historical lookup index.
ALTER TABLE project_revision
    ADD CONSTRAINT project_revision_studio_schema_version_check
    CHECK (studio_schema_version IN (1, 2));

CREATE INDEX project_revision_paper_history_idx
    ON project_revision(owner_user_id, project_id, version)
    WHERE studio_type = 'PAPER';

