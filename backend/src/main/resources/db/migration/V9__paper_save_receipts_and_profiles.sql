ALTER TABLE project_revision ADD CONSTRAINT project_revision_save_result_uq
    UNIQUE (id, project_id, owner_user_id, version);

CREATE TABLE idempotency_record (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    route_key VARCHAR NOT NULL,
    request_id UUID NOT NULL,
    request_hash BYTEA NOT NULL CHECK (octet_length(request_hash) = 32),
    request_encoding_version INTEGER NOT NULL CHECK (request_encoding_version > 0),
    resource_id UUID NOT NULL,
    result_version BIGINT NOT NULL CHECK (result_version > 0),
    result_revision_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    UNIQUE (user_id, route_key, request_id),
    FOREIGN KEY (resource_id, user_id) REFERENCES project(id, owner_user_id) ON DELETE CASCADE,
    FOREIGN KEY (result_revision_id, resource_id, user_id, result_version)
        REFERENCES project_revision(id, project_id, owner_user_id, version) ON DELETE CASCADE,
    CHECK (route_key = 'PUT /projects/' || resource_id::VARCHAR || '/configuration'),
    CHECK (expires_at = created_at + INTERVAL '24 hours')
);
CREATE INDEX idempotency_record_expiry_idx ON idempotency_record(expires_at);

CREATE FUNCTION guard_paper_save_idempotency_record() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    sampled_at TIMESTAMPTZ;
    trusted_boundary TIMESTAMPTZ;
BEGIN
    IF TG_OP = 'UPDATE' THEN
        RAISE EXCEPTION 'SAVE idempotency receipts are immutable' USING ERRCODE = '55000';
    END IF;
    IF pg_trigger_depth() > 1 THEN
        RETURN OLD;
    END IF;
    sampled_at := clock_timestamp();
    IF OLD.expires_at <= sampled_at THEN
        SELECT watermark_at INTO trusted_boundary
          FROM database_clock_watermark
         WHERE singleton AND lifecycle_state = 'ACTIVE'
           AND watermark_at BETWEEN sampled_at - INTERVAL '100 milliseconds'
                                AND sampled_at + INTERVAL '100 milliseconds';
        IF trusted_boundary IS NOT NULL AND OLD.expires_at <= trusted_boundary THEN
            RETURN OLD;
        END IF;
    END IF;
    RAISE EXCEPTION 'live SAVE idempotency receipt cannot be deleted' USING ERRCODE = '55000';
END;
$$;
CREATE TRIGGER paper_save_idempotency_record_guard
    BEFORE UPDATE OR DELETE ON idempotency_record
    FOR EACH ROW EXECUTE FUNCTION guard_paper_save_idempotency_record();

CREATE FUNCTION guard_paper_profile_immutable() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'released Paper profile definitions are immutable' USING ERRCODE = '55000';
END;
$$;
CREATE TRIGGER paper_stock_profile_immutable
    BEFORE UPDATE OR DELETE ON paper_stock_profile
    FOR EACH ROW EXECUTE FUNCTION guard_paper_profile_immutable();
CREATE TRIGGER paper_sheet_profile_immutable
    BEFORE UPDATE OR DELETE ON paper_sheet_profile
    FOR EACH ROW EXECUTE FUNCTION guard_paper_profile_immutable();

INSERT INTO paper_stock_profile(profile_code, profile_version, display_name, category, gsm, thickness, thickness_unit)
VALUES
    ('PAPER_OFFICE_80', 1, 'Office paper 80 g/m²', 'PAPER', 80, NULL, NULL),
    ('PAPER_CARD_160', 1, 'Card 160 g/m²', 'CARD', 160, 0.20, 'mm'),
    ('PAPER_CARD_250', 1, 'Card 250 g/m²', 'CARD', 250, 0.30, 'mm');

INSERT INTO paper_sheet_profile(profile_code, profile_version, display_name, width, height, unit, supported_orientations)
VALUES
    ('ISO_A4', 1, 'A4', 210, 297, 'mm', ARRAY['PORTRAIT', 'LANDSCAPE']::VARCHAR[]),
    ('ISO_A3', 1, 'A3', 297, 420, 'mm', ARRAY['PORTRAIT', 'LANDSCAPE']::VARCHAR[]);

REVOKE ALL ON TABLE idempotency_record FROM PUBLIC;
GRANT SELECT, INSERT, DELETE ON TABLE idempotency_record TO makerverse_app;
REVOKE ALL ON FUNCTION guard_paper_save_idempotency_record(), guard_paper_profile_immutable() FROM PUBLIC;
GRANT SELECT ON TABLE paper_stock_profile, paper_sheet_profile TO makerverse_app;
