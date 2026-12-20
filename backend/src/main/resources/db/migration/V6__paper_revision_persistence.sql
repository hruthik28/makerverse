ALTER TABLE project_revision
    ADD COLUMN canonical_profile VARCHAR,
    ADD COLUMN canonical_snapshot BYTEA,
    ADD COLUMN profile_snapshots JSONB;

ALTER TABLE project_revision
    ADD CONSTRAINT project_revision_fingerprint_length_check
        CHECK (octet_length(configuration_hash) = 32) NOT VALID,
    ADD CONSTRAINT project_revision_canonical_snapshot_all_or_none_check
        CHECK ((canonical_profile IS NULL AND canonical_snapshot IS NULL AND profile_snapshots IS NULL)
            OR (canonical_profile IS NOT NULL AND canonical_snapshot IS NOT NULL AND profile_snapshots IS NOT NULL)),
    ADD CONSTRAINT project_revision_canonical_profile_check
        CHECK (canonical_profile IS NULL OR canonical_profile = 'MAKERVERSE-CONFIG-CANON-1'),
    ADD CONSTRAINT project_revision_profile_snapshots_array_check
        CHECK (profile_snapshots IS NULL OR jsonb_typeof(profile_snapshots) = 'array');

CREATE TABLE paper_stock_profile (
    profile_code VARCHAR NOT NULL,
    profile_version INTEGER NOT NULL CHECK (profile_version > 0),
    display_name VARCHAR NOT NULL,
    category VARCHAR NOT NULL,
    gsm NUMERIC NOT NULL CHECK (gsm > 0),
    thickness NUMERIC CHECK (thickness IS NULL OR thickness > 0),
    thickness_unit VARCHAR,
    PRIMARY KEY (profile_code, profile_version),
    CHECK ((thickness IS NULL) = (thickness_unit IS NULL))
);

CREATE TABLE paper_sheet_profile (
    profile_code VARCHAR NOT NULL,
    profile_version INTEGER NOT NULL CHECK (profile_version > 0),
    display_name VARCHAR NOT NULL,
    width NUMERIC NOT NULL CHECK (width > 0),
    height NUMERIC NOT NULL CHECK (height > 0),
    unit VARCHAR NOT NULL,
    supported_orientations VARCHAR[] NOT NULL,
    PRIMARY KEY (profile_code, profile_version),
    CHECK (cardinality(supported_orientations) > 0),
    CHECK (array_position(supported_orientations, NULL) IS NULL),
    CHECK (supported_orientations <@ ARRAY['PORTRAIT', 'LANDSCAPE']::VARCHAR[])
);

CREATE TABLE paper_configuration (
    revision_id UUID PRIMARY KEY,
    studio_type VARCHAR NOT NULL DEFAULT 'PAPER' CHECK (studio_type = 'PAPER'),
    model_family VARCHAR CHECK (model_family IN ('CUBE', 'CUBOID', 'TRIANGULAR_PRISM', 'SQUARE_PYRAMID')),
    dimensions JSONB NOT NULL CHECK (jsonb_typeof(dimensions) = 'object'),
    stock_source VARCHAR CHECK (stock_source IN ('PROFILE', 'CUSTOM')),
    stock_profile_code VARCHAR,
    stock_profile_version INTEGER,
    stock_category VARCHAR,
    stock_name VARCHAR,
    stock_gsm NUMERIC CHECK (stock_gsm IS NULL OR stock_gsm > 0),
    stock_thickness NUMERIC CHECK (stock_thickness IS NULL OR stock_thickness > 0),
    stock_thickness_unit VARCHAR,
    sheet_source VARCHAR CHECK (sheet_source IN ('PROFILE', 'CUSTOM')),
    sheet_profile_code VARCHAR,
    sheet_profile_version INTEGER,
    sheet_width NUMERIC CHECK (sheet_width IS NULL OR sheet_width > 0),
    sheet_height NUMERIC CHECK (sheet_height IS NULL OR sheet_height > 0),
    sheet_unit VARCHAR,
    sheet_orientation VARCHAR CHECK (sheet_orientation IN ('PORTRAIT', 'LANDSCAPE')),
    margin_top NUMERIC CHECK (margin_top IS NULL OR margin_top >= 0),
    margin_right NUMERIC CHECK (margin_right IS NULL OR margin_right >= 0),
    margin_bottom NUMERIC CHECK (margin_bottom IS NULL OR margin_bottom >= 0),
    margin_left NUMERIC CHECK (margin_left IS NULL OR margin_left >= 0),
    margin_unit VARCHAR,
    copy_count INTEGER CHECK (copy_count IS NULL OR copy_count > 0),
    layout_adjustments JSONB,
    null_fields VARCHAR[] NOT NULL DEFAULT '{}',
    FOREIGN KEY (revision_id, studio_type) REFERENCES project_revision(id, studio_type) ON DELETE CASCADE,
    FOREIGN KEY (stock_profile_code, stock_profile_version)
        REFERENCES paper_stock_profile(profile_code, profile_version),
    FOREIGN KEY (sheet_profile_code, sheet_profile_version)
        REFERENCES paper_sheet_profile(profile_code, profile_version),
    CHECK ((stock_profile_code IS NULL) = (stock_profile_version IS NULL)),
    CHECK ((sheet_profile_code IS NULL) = (sheet_profile_version IS NULL)),
    CHECK (
        ('/stock' = ANY(null_fields) AND stock_source IS NULL AND stock_profile_code IS NULL
            AND stock_profile_version IS NULL AND stock_category IS NULL AND stock_name IS NULL
            AND stock_gsm IS NULL AND stock_thickness IS NULL AND stock_thickness_unit IS NULL)
        OR ('/stock' <> ALL(null_fields) AND stock_source IS NULL AND stock_profile_code IS NULL
            AND stock_profile_version IS NULL AND stock_category IS NULL
            AND stock_name IS NULL AND stock_gsm IS NULL AND stock_thickness IS NULL AND stock_thickness_unit IS NULL)
        OR ('/stock' <> ALL(null_fields) AND stock_source = 'PROFILE' AND stock_profile_code IS NOT NULL
            AND stock_category IS NULL AND stock_name IS NULL AND stock_gsm IS NULL
            AND stock_thickness IS NULL AND stock_thickness_unit IS NULL)
        OR ('/stock' <> ALL(null_fields) AND stock_source = 'CUSTOM' AND stock_profile_code IS NULL
            AND stock_profile_version IS NULL AND (stock_gsm IS NULL OR stock_gsm > 0)
            AND (stock_thickness IS NULL OR stock_thickness > 0)
            AND ((stock_thickness IS NULL) = (stock_thickness_unit IS NULL)))
    ),
    CHECK (
        (sheet_source IS NULL AND sheet_profile_code IS NULL AND sheet_width IS NULL AND sheet_height IS NULL
            AND sheet_unit IS NULL AND sheet_orientation IS NULL AND margin_top IS NULL AND margin_right IS NULL
            AND margin_bottom IS NULL AND margin_left IS NULL AND margin_unit IS NULL)
        OR (sheet_source = 'PROFILE' AND sheet_profile_code IS NOT NULL AND sheet_width IS NULL
            AND sheet_height IS NULL AND sheet_unit IS NULL)
        OR (sheet_source = 'CUSTOM' AND sheet_profile_code IS NULL
            AND ((sheet_width IS NULL AND sheet_height IS NULL) OR sheet_unit IS NOT NULL))
    ),
    CHECK ((margin_top IS NULL AND margin_right IS NULL AND margin_bottom IS NULL AND margin_left IS NULL)
        = (margin_unit IS NULL)),
    CHECK (layout_adjustments IS NULL OR
        (jsonb_typeof(layout_adjustments) = 'array' AND jsonb_array_length(layout_adjustments) > 0)),
    CHECK (cardinality(null_fields) <= 1),
    CHECK (null_fields <@ ARRAY['/stock']::VARCHAR[])
);

CREATE TABLE project_operation_receipt (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES app_user(id),
    operation_kind VARCHAR NOT NULL CHECK (operation_kind IN ('CREATE', 'COPY')),
    operation_id UUID NOT NULL,
    request_hash BYTEA NOT NULL CHECK (octet_length(request_hash) = 32),
    result_project_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    result_deleted_at TIMESTAMPTZ,
    expires_at TIMESTAMPTZ,
    UNIQUE (owner_user_id, operation_kind, operation_id),
    CHECK ((result_deleted_at IS NULL AND expires_at IS NULL)
        OR (result_deleted_at IS NOT NULL AND expires_at = result_deleted_at + INTERVAL '30 days'))
);
CREATE INDEX project_operation_receipt_owner_result_idx
    ON project_operation_receipt(owner_user_id, result_project_id);
CREATE INDEX project_operation_receipt_expiry_idx
    ON project_operation_receipt(expires_at) WHERE expires_at IS NOT NULL;

CREATE FUNCTION enforce_paper_revision_snapshot() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.studio_type = 'PAPER' AND (
        NEW.canonical_profile IS DISTINCT FROM 'MAKERVERSE-CONFIG-CANON-1'
        OR NEW.canonical_snapshot IS NULL
        OR NEW.profile_snapshots IS NULL
        OR NOT EXISTS (SELECT 1 FROM paper_configuration WHERE revision_id = NEW.id)
    ) THEN
        RAISE EXCEPTION 'Paper revision requires canonical snapshot and exactly one Paper subtype'
            USING ERRCODE = '23514', CONSTRAINT = 'paper_revision_snapshot_complete_check';
    END IF;
    RETURN NULL;
END;
$$;

CREATE CONSTRAINT TRIGGER paper_revision_snapshot_complete
    AFTER INSERT ON project_revision
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW EXECUTE FUNCTION enforce_paper_revision_snapshot();

GRANT SELECT, INSERT ON TABLE paper_configuration TO makerverse_app;
GRANT SELECT ON TABLE paper_stock_profile, paper_sheet_profile TO makerverse_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE project_operation_receipt TO makerverse_app;
