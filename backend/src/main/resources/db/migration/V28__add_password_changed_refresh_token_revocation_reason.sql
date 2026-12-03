ALTER TABLE refresh_tokens
    DROP CONSTRAINT ck_refresh_tokens_revocation_reason;

ALTER TABLE refresh_tokens
    ADD CONSTRAINT ck_refresh_tokens_revocation_reason CHECK (
        revocation_reason IS NULL OR
        revocation_reason IN ('ROTATED', 'LOGOUT', 'REUSE_DETECTED', 'PASSWORD_CHANGED')
    );
