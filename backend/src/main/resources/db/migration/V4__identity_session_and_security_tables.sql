CREATE TABLE auth_session (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    token_hash BYTEA NOT NULL UNIQUE,
    csrf_token_hash BYTEA NOT NULL,
    csrf_token_ciphertext BYTEA NOT NULL,
    csrf_encryption_key_id VARCHAR NOT NULL,
    credential_version BIGINT NOT NULL CHECK (credential_version >= 1),
    created_at TIMESTAMPTZ NOT NULL,
    last_seen_at TIMESTAMPTZ NOT NULL,
    idle_expires_at TIMESTAMPTZ NOT NULL,
    absolute_expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    CHECK (created_at <= last_seen_at),
    CHECK (last_seen_at < absolute_expires_at),
    CHECK (idle_expires_at <= absolute_expires_at)
);
CREATE INDEX auth_session_user_idx ON auth_session(user_id);
CREATE INDEX auth_session_expiry_idx ON auth_session(idle_expires_at, absolute_expires_at)
    WHERE revoked_at IS NULL;

CREATE TABLE pre_auth_session (
    id UUID PRIMARY KEY,
    token_hash BYTEA NOT NULL UNIQUE,
    csrf_token_hash BYTEA NOT NULL,
    csrf_token_ciphertext BYTEA NOT NULL,
    csrf_encryption_key_id VARCHAR NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    CHECK (created_at < expires_at)
);
CREATE INDEX pre_auth_session_expiry_idx ON pre_auth_session(expires_at);

CREATE TABLE rate_limit_bucket (
    scope VARCHAR NOT NULL,
    key_digest BYTEA NOT NULL,
    key_version INTEGER NOT NULL CHECK (key_version >= 1),
    window_start TIMESTAMPTZ NOT NULL,
    attempt_count INTEGER NOT NULL CHECK (attempt_count >= 0),
    expires_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (scope, key_digest, key_version, window_start),
    CHECK (expires_at > window_start)
);
CREATE INDEX rate_limit_bucket_expiry_idx ON rate_limit_bucket(expires_at);

CREATE TABLE password_reset_token (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    token_hash BYTEA NOT NULL UNIQUE,
    credential_version BIGINT NOT NULL CHECK (credential_version >= 1),
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    CHECK (created_at < expires_at),
    CHECK (used_at IS NULL OR used_at >= created_at),
    CHECK (revoked_at IS NULL OR revoked_at >= created_at)
);
CREATE INDEX password_reset_token_user_idx ON password_reset_token(user_id);
CREATE INDEX password_reset_token_expiry_idx ON password_reset_token(expires_at)
    WHERE used_at IS NULL AND revoked_at IS NULL;

CREATE TABLE email_verification_token (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    token_hash BYTEA NOT NULL UNIQUE,
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    CHECK (created_at < expires_at),
    CHECK (used_at IS NULL OR used_at >= created_at),
    CHECK (revoked_at IS NULL OR revoked_at >= created_at)
);
CREATE INDEX email_verification_token_user_idx ON email_verification_token(user_id);
CREATE INDEX email_verification_token_expiry_idx ON email_verification_token(expires_at)
    WHERE used_at IS NULL AND revoked_at IS NULL;

GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE auth_session TO makerverse_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE pre_auth_session TO makerverse_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE rate_limit_bucket TO makerverse_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE password_reset_token TO makerverse_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE email_verification_token TO makerverse_app;
