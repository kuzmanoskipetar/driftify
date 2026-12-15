CREATE INDEX idx_email_verification_tokens_cleanup
    ON email_verification_tokens (
        COALESCE(verified_at, invalidated_at, expires_at),
        id
    );

CREATE INDEX idx_password_reset_tokens_cleanup
    ON password_reset_tokens (
        COALESCE(used_at, invalidated_at, expires_at),
        id
    );
