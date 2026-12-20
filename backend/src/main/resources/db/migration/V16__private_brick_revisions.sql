CREATE TABLE brick_catalogue_release (
    catalogue_version INTEGER NOT NULL CHECK (catalogue_version > 0),
    release_id VARCHAR NOT NULL CHECK (release_id ~ '^[A-Za-z0-9_-]+$'),
    content_sha256 BYTEA NOT NULL CHECK (octet_length(content_sha256) = 32),
    released_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (catalogue_version, release_id),
    UNIQUE (catalogue_version, release_id, content_sha256)
);

-- T10-GENERIC-CANDIDATE-1 is an immutable synthetic digital catalogue release.
-- The hash is the canonical manifest digest computed by BrickCatalogueRelease.
INSERT INTO brick_catalogue_release(catalogue_version, release_id, content_sha256, released_at)
VALUES (1, 'T10-GENERIC-CANDIDATE-1', decode('a92be8d6d1f3d958249cd5aaeb1083d14e11e201e5478b2a5180af7b8f069b11', 'hex'), TIMESTAMPTZ '2026-12-13 00:00:00+00');

CREATE FUNCTION reject_brick_catalogue_release_mutation() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Brick catalogue releases are immutable' USING ERRCODE = '55000';
END;
$$;
CREATE TRIGGER brick_catalogue_release_immutable
    BEFORE UPDATE OR DELETE ON brick_catalogue_release
    FOR EACH ROW EXECUTE FUNCTION reject_brick_catalogue_release_mutation();

CREATE TABLE brick_configuration (
    revision_id UUID PRIMARY KEY,
    studio_type VARCHAR NOT NULL DEFAULT 'BRICK' CHECK (studio_type = 'BRICK'),
    catalogue_version INTEGER NOT NULL,
    catalogue_release_id VARCHAR NOT NULL,
    catalogue_sha256 BYTEA NOT NULL CHECK (octet_length(catalogue_sha256) = 32),
    canonical_configuration BYTEA NOT NULL CHECK (octet_length(canonical_configuration) BETWEEN 2 AND 1048576),
    FOREIGN KEY (revision_id, studio_type) REFERENCES project_revision(id, studio_type) ON DELETE CASCADE,
    FOREIGN KEY (catalogue_version, catalogue_release_id, catalogue_sha256)
        REFERENCES brick_catalogue_release(catalogue_version, release_id, content_sha256)
);
CREATE INDEX brick_configuration_release_idx
    ON brick_configuration(catalogue_version, catalogue_release_id);

CREATE FUNCTION enforce_brick_revision_snapshot() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.studio_type = 'BRICK' AND (
        NEW.canonical_profile IS DISTINCT FROM 'MAKERVERSE-CONFIG-CANON-1'
        OR NEW.canonical_snapshot IS NULL
        OR NEW.profile_snapshots IS DISTINCT FROM '[]'::jsonb
        OR NOT EXISTS (SELECT 1 FROM brick_configuration WHERE revision_id = NEW.id)
    ) THEN
        RAISE EXCEPTION 'Brick revision requires canonical snapshot and exactly one Brick subtype'
            USING ERRCODE = '23514', CONSTRAINT = 'brick_revision_snapshot_complete_check';
    END IF;
    RETURN NULL;
END;
$$;
CREATE CONSTRAINT TRIGGER brick_revision_snapshot_complete
    AFTER INSERT ON project_revision DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW EXECUTE FUNCTION enforce_brick_revision_snapshot();

REVOKE ALL ON TABLE brick_catalogue_release, brick_configuration FROM PUBLIC, makerverse_app;
GRANT SELECT ON TABLE brick_catalogue_release TO makerverse_app;
GRANT SELECT, INSERT ON TABLE brick_configuration TO makerverse_app;
REVOKE ALL ON FUNCTION reject_brick_catalogue_release_mutation(), enforce_brick_revision_snapshot() FROM PUBLIC;
