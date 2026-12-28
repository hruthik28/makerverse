CREATE TABLE project_member (
    project_id UUID NOT NULL REFERENCES project(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES app_user(id),
    role VARCHAR NOT NULL CHECK (role IN ('VIEWER', 'EDITOR')),
    granted_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (project_id, user_id)
);
CREATE INDEX project_member_user_idx ON project_member(user_id, project_id);

CREATE TABLE project_assistance (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES project(id) ON DELETE CASCADE,
    author_id UUID NOT NULL REFERENCES app_user(id),
    message VARCHAR(2000) NOT NULL CHECK (char_length(message) BETWEEN 1 AND 2000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX project_assistance_project_idx ON project_assistance(project_id, created_at, id);

CREATE TABLE project_workflow (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES project(id) ON DELETE CASCADE,
    created_by UUID NOT NULL REFERENCES app_user(id),
    title VARCHAR(120) NOT NULL CHECK (char_length(title) BETWEEN 1 AND 120),
    state VARCHAR NOT NULL CHECK (state IN ('OPEN', 'IN_PROGRESS', 'DONE')),
    version BIGINT NOT NULL DEFAULT 1 CHECK (version >= 1),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX project_workflow_project_idx ON project_workflow(project_id, updated_at, id);

CREATE TABLE project_collaboration_audit (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL REFERENCES project(id) ON DELETE CASCADE,
    actor_id UUID NOT NULL REFERENCES app_user(id),
    action VARCHAR(40) NOT NULL,
    subject_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
GRANT SELECT, INSERT, UPDATE, DELETE ON project_member TO makerverse_app;
GRANT SELECT, INSERT ON project_assistance, project_collaboration_audit TO makerverse_app;
GRANT SELECT, INSERT, UPDATE ON project_workflow TO makerverse_app;
