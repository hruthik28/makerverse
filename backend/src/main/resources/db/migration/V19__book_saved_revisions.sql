CREATE TABLE book_configuration (
    revision_id UUID PRIMARY KEY,
    studio_type VARCHAR NOT NULL DEFAULT 'BOOK' CHECK (studio_type = 'BOOK'),
    canonical_configuration BYTEA NOT NULL CHECK (octet_length(canonical_configuration) BETWEEN 2 AND 8192),
    FOREIGN KEY (revision_id, studio_type) REFERENCES project_revision(id, studio_type) ON DELETE CASCADE
);

CREATE FUNCTION enforce_book_revision_snapshot() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.studio_type = 'BOOK' AND (
        NEW.canonical_profile IS DISTINCT FROM 'MAKERVERSE-CONFIG-CANON-1'
        OR NEW.canonical_snapshot IS NULL
        OR NEW.profile_snapshots IS DISTINCT FROM '[]'::jsonb
        OR NOT EXISTS (SELECT 1 FROM book_configuration WHERE revision_id = NEW.id)
    ) THEN
        RAISE EXCEPTION 'Book revision requires canonical snapshot and Book configuration'
            USING ERRCODE = '23514', CONSTRAINT = 'book_revision_snapshot_complete_check';
    END IF;
    RETURN NULL;
END;
$$;
CREATE CONSTRAINT TRIGGER book_revision_snapshot_complete
    AFTER INSERT ON project_revision DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW EXECUTE FUNCTION enforce_book_revision_snapshot();

REVOKE ALL ON TABLE book_configuration FROM PUBLIC, makerverse_app;
GRANT SELECT, INSERT ON TABLE book_configuration TO makerverse_app;
REVOKE ALL ON FUNCTION enforce_book_revision_snapshot() FROM PUBLIC;
