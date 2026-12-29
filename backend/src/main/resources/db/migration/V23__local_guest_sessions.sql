-- Guest identities are isolated from credential authentication and expire at a fixed time.
ALTER TABLE app_user ADD COLUMN guest_expires_at TIMESTAMPTZ;
CREATE INDEX app_user_guest_expiry_idx ON app_user(guest_expires_at, id)
    WHERE guest_expires_at IS NOT NULL;
