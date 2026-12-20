CREATE TABLE app_user (
    id UUID PRIMARY KEY,
    email_normalized VARCHAR NOT NULL UNIQUE,
    registration_status VARCHAR NOT NULL CHECK (registration_status IN ('PENDING_VERIFICATION', 'ACTIVE')),
    email_verified_at TIMESTAMPTZ,
    registration_expires_at TIMESTAMPTZ,
    password_hash TEXT NOT NULL,
    credential_version BIGINT NOT NULL DEFAULT 1 CHECK (credential_version >= 1),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    password_changed_at TIMESTAMPTZ NOT NULL,
    disabled_at TIMESTAMPTZ,
    CHECK ((registration_status = 'PENDING_VERIFICATION' AND registration_expires_at IS NOT NULL)
        OR (registration_status = 'ACTIVE' AND registration_expires_at IS NULL))
);

CREATE TABLE project (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES app_user(id),
    studio_type VARCHAR NOT NULL CHECK (studio_type IN ('PAPER', 'BOOK', 'BRICK')),
    name VARCHAR NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    current_version BIGINT NOT NULL DEFAULT 1 CHECK (current_version >= 1),
    metadata_version BIGINT NOT NULL DEFAULT 1 CHECK (metadata_version >= 1),
    UNIQUE (id, owner_user_id),
    UNIQUE (id, studio_type)
);
CREATE INDEX project_owner_updated_idx ON project(owner_user_id, updated_at DESC);

CREATE TABLE project_revision (
    id UUID PRIMARY KEY,
    project_id UUID NOT NULL,
    owner_user_id UUID NOT NULL,
    version BIGINT NOT NULL CHECK (version >= 1),
    studio_type VARCHAR NOT NULL CHECK (studio_type IN ('PAPER', 'BOOK', 'BRICK')),
    studio_schema_version INTEGER NOT NULL,
    derivation_version VARCHAR NOT NULL,
    template_code VARCHAR,
    template_version INTEGER,
    created_at TIMESTAMPTZ NOT NULL,
    configuration_hash BYTEA NOT NULL,
    CHECK ((template_code IS NULL) = (template_version IS NULL)),
    UNIQUE (project_id, version),
    UNIQUE (id, project_id),
    UNIQUE (id, project_id, owner_user_id),
    UNIQUE (id, studio_type),
    FOREIGN KEY (project_id, owner_user_id) REFERENCES project(id, owner_user_id) ON DELETE CASCADE,
    FOREIGN KEY (project_id, studio_type) REFERENCES project(id, studio_type) ON DELETE CASCADE
);
