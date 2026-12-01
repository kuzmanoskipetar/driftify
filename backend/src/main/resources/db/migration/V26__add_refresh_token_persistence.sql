CREATE SEQUENCE refresh_tokens_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE refresh_tokens (
    id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    family_id UUID NOT NULL,
    expires_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    created_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    revoked_at TIMESTAMP(6) WITHOUT TIME ZONE,
    revocation_reason VARCHAR(50),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_refresh_tokens PRIMARY KEY (id),
    CONSTRAINT uq_refresh_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_user
        FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_refresh_tokens_token_hash CHECK (
        token_hash ~ '^[0-9a-f]{64}$'
    ),
    CONSTRAINT ck_refresh_tokens_expiration CHECK (
        expires_at > created_at
    ),
    CONSTRAINT ck_refresh_tokens_revocation_reason CHECK (
        revocation_reason IS NULL OR
        revocation_reason IN ('ROTATED', 'LOGOUT', 'REUSE_DETECTED')
    ),
    CONSTRAINT ck_refresh_tokens_revocation CHECK (
        (
            revoked_at IS NULL AND
            revocation_reason IS NULL
        ) OR
        (
            revoked_at IS NOT NULL AND
            revocation_reason IS NOT NULL AND
            revoked_at >= created_at
        )
    )
);

CREATE INDEX idx_refresh_tokens_active_family
    ON refresh_tokens (family_id, id)
    WHERE revoked_at IS NULL;

CREATE INDEX idx_refresh_tokens_active_user
    ON refresh_tokens (user_id, id)
    WHERE revoked_at IS NULL;
