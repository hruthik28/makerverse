-- Append-only audit records for explicitly confirmed template applications.
-- Revision identifiers remain recorded even after normal revision retention.
CREATE TABLE template_application_receipt (
    owner_user_id UUID NOT NULL,
    operation_id UUID NOT NULL,
    project_id UUID NOT NULL,
    revision_id UUID NOT NULL,
    revision_version BIGINT NOT NULL CHECK (revision_version > 0),
    studio_type VARCHAR(16) NOT NULL CHECK (studio_type IN ('BOOK','BRICK','PAPER')),
    template_id VARCHAR(80) NOT NULL,
    template_version INTEGER NOT NULL CHECK (template_version > 0),
    outcome VARCHAR(16) NOT NULL CHECK (outcome = 'APPLIED'),
    applied_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (owner_user_id, operation_id)
);
REVOKE ALL ON TABLE template_application_receipt FROM PUBLIC;
GRANT SELECT, INSERT ON TABLE template_application_receipt TO makerverse_app;

CREATE TABLE studio_restore_receipt (
    owner_user_id UUID NOT NULL,
    operation_id UUID NOT NULL,
    project_id UUID NOT NULL,
    source_version BIGINT NOT NULL CHECK (source_version > 0),
    revision_id UUID NOT NULL,
    revision_version BIGINT NOT NULL CHECK (revision_version > 0),
    studio_type VARCHAR(16) NOT NULL CHECK (studio_type IN ('BOOK','BRICK','PAPER')),
    restored_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (owner_user_id, operation_id)
);
REVOKE ALL ON TABLE studio_restore_receipt FROM PUBLIC;
GRANT SELECT, INSERT ON TABLE studio_restore_receipt TO makerverse_app;

-- Archiving removes a project from the active list while retaining its revisions and audit trail.
CREATE TABLE project_archive_receipt (
    project_id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL,
    operation_id UUID NOT NULL,
    metadata_version BIGINT NOT NULL CHECK (metadata_version > 0),
    current_version BIGINT NOT NULL CHECK (current_version >= 0),
    archived_at TIMESTAMPTZ NOT NULL,
    UNIQUE (owner_user_id, operation_id)
);
REVOKE ALL ON TABLE project_archive_receipt FROM PUBLIC;
GRANT SELECT, INSERT ON TABLE project_archive_receipt TO makerverse_app;

CREATE FUNCTION guard_archived_project_write() RETURNS trigger
LANGUAGE plpgsql SET search_path = pg_catalog, public, pg_temp AS $$
DECLARE target_project UUID;
BEGIN
    IF TG_TABLE_NAME = 'project' THEN target_project := OLD.id;
    ELSE target_project := NEW.project_id;
    END IF;
    IF EXISTS (SELECT 1 FROM public.project_archive_receipt WHERE project_id=target_project) THEN
        RAISE EXCEPTION 'archived project is read only' USING ERRCODE = 'MV001';
    END IF;
    RETURN NEW;
END;
$$;
REVOKE ALL ON FUNCTION guard_archived_project_write() FROM PUBLIC;
CREATE TRIGGER project_archive_write_guard BEFORE UPDATE ON project
    FOR EACH ROW EXECUTE FUNCTION guard_archived_project_write();
CREATE TRIGGER project_revision_archive_write_guard BEFORE INSERT ON project_revision
    FOR EACH ROW EXECUTE FUNCTION guard_archived_project_write();
