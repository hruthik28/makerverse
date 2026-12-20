ALTER TABLE app_user
    ADD CONSTRAINT app_user_verification_status_consistency_check
    CHECK (
        (registration_status = 'PENDING_VERIFICATION'
            AND email_verified_at IS NULL
            AND registration_expires_at IS NOT NULL)
        OR
        (registration_status = 'ACTIVE'
            AND email_verified_at IS NOT NULL
            AND registration_expires_at IS NULL)
    );
