CREATE UNIQUE INDEX email_verification_token_id_user_unique ON email_verification_token(id,user_id);
CREATE UNIQUE INDEX password_reset_token_id_user_unique ON password_reset_token(id,user_id);

CREATE TABLE auth_email_outbox (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    message_kind VARCHAR NOT NULL CHECK (message_kind IN ('VERIFY_EMAIL', 'PASSWORD_RESET')),
    verification_token_id UUID,
    password_reset_token_id UUID,
    encrypted_delivery_secret BYTEA,
    encryption_key_id VARCHAR NOT NULL,
    payload_format_version INTEGER NOT NULL CHECK (payload_format_version = 1),
    status VARCHAR NOT NULL CHECK (status IN ('PENDING', 'SENDING', 'DELIVERED', 'FAILED', 'EXPIRED')),
    created_at TIMESTAMPTZ NOT NULL,
    available_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    attempt_count INTEGER NOT NULL DEFAULT 0 CHECK (attempt_count >= 0),
    lease_until TIMESTAMPTZ,
    delivered_at TIMESTAMPTZ,
    last_failure_code VARCHAR(64),
    CHECK (created_at < expires_at),
    CHECK (available_at <= expires_at),
    CHECK ((message_kind = 'VERIFY_EMAIL' AND verification_token_id IS NOT NULL AND password_reset_token_id IS NULL)
        OR (message_kind = 'PASSWORD_RESET' AND password_reset_token_id IS NOT NULL AND verification_token_id IS NULL)),
    FOREIGN KEY (verification_token_id,user_id) REFERENCES email_verification_token(id,user_id) ON DELETE CASCADE,
    FOREIGN KEY (password_reset_token_id,user_id) REFERENCES password_reset_token(id,user_id) ON DELETE CASCADE,
    CHECK ((status = 'SENDING') = (lease_until IS NOT NULL)),
    CHECK ((status = 'DELIVERED') = (delivered_at IS NOT NULL)),
    CHECK ((status IN ('PENDING', 'SENDING') AND encrypted_delivery_secret IS NOT NULL)
        OR (status IN ('DELIVERED', 'FAILED', 'EXPIRED') AND encrypted_delivery_secret IS NULL))
);

CREATE UNIQUE INDEX auth_email_outbox_verify_token_unique ON auth_email_outbox(verification_token_id)
    WHERE verification_token_id IS NOT NULL;
CREATE UNIQUE INDEX auth_email_outbox_reset_token_unique ON auth_email_outbox(password_reset_token_id)
    WHERE password_reset_token_id IS NOT NULL;
CREATE INDEX auth_email_outbox_dispatch_idx ON auth_email_outbox(available_at, created_at)
    WHERE status IN ('PENDING', 'SENDING');
CREATE INDEX auth_email_outbox_expiry_idx ON auth_email_outbox(expires_at);

CREATE FUNCTION validate_auth_email_outbox_token_expiry() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE token_expiry TIMESTAMPTZ;
BEGIN
    IF NEW.message_kind='VERIFY_EMAIL' THEN
        SELECT expires_at INTO token_expiry FROM email_verification_token
         WHERE id=NEW.verification_token_id AND user_id=NEW.user_id;
    ELSE
        SELECT expires_at INTO token_expiry FROM password_reset_token
         WHERE id=NEW.password_reset_token_id AND user_id=NEW.user_id;
    END IF;
    IF token_expiry IS NULL OR NEW.expires_at>token_expiry THEN
        RAISE EXCEPTION 'email outbox expiry exceeds or lacks its token expiry'
            USING ERRCODE='23514', CONSTRAINT='auth_email_outbox_token_expiry_check';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER auth_email_outbox_token_expiry_guard
    BEFORE INSERT OR UPDATE OF message_kind,verification_token_id,password_reset_token_id,user_id,expires_at
    ON auth_email_outbox FOR EACH ROW EXECUTE FUNCTION validate_auth_email_outbox_token_expiry();

GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE auth_email_outbox TO makerverse_app;
