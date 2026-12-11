CREATE SEQUENCE email_verification_tokens_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE email_verification_tokens (
    id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    created_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    expires_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    verified_at TIMESTAMP(6) WITHOUT TIME ZONE,
    invalidated_at TIMESTAMP(6) WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_email_verification_tokens PRIMARY KEY (id),
    CONSTRAINT uq_email_verification_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_email_verification_tokens_user
        FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_email_verification_tokens_token_hash CHECK (
        token_hash ~ '^[0-9a-f]{64}$'
    ),
    CONSTRAINT ck_email_verification_tokens_expiration CHECK (
        expires_at > created_at
    ),
    CONSTRAINT ck_email_verification_tokens_verified_at CHECK (
        verified_at IS NULL OR verified_at >= created_at
    ),
    CONSTRAINT ck_email_verification_tokens_invalidated_at CHECK (
        invalidated_at IS NULL OR invalidated_at >= created_at
    ),
    CONSTRAINT ck_email_verification_tokens_single_outcome CHECK (
        verified_at IS NULL OR invalidated_at IS NULL
    )
);

CREATE INDEX idx_email_verification_tokens_active_user
    ON email_verification_tokens (user_id, id)
    WHERE verified_at IS NULL AND invalidated_at IS NULL;
