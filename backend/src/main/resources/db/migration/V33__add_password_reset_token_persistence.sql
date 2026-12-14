CREATE SEQUENCE password_reset_tokens_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE password_reset_tokens (
    id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    created_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    expires_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    used_at TIMESTAMP(6) WITHOUT TIME ZONE,
    invalidated_at TIMESTAMP(6) WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_password_reset_tokens
        PRIMARY KEY (id),
    CONSTRAINT uq_password_reset_tokens_token_hash
        UNIQUE (token_hash),
    CONSTRAINT fk_password_reset_tokens_user
        FOREIGN KEY (user_id)
            REFERENCES users (id),
    CONSTRAINT ck_password_reset_tokens_token_hash
        CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT ck_password_reset_tokens_expiration
        CHECK (expires_at > created_at),
    CONSTRAINT ck_password_reset_tokens_used_at
        CHECK (used_at IS NULL OR used_at >= created_at),
    CONSTRAINT ck_password_reset_tokens_invalidated_at
        CHECK (invalidated_at IS NULL OR invalidated_at >= created_at),
    CONSTRAINT ck_password_reset_tokens_single_outcome
        CHECK (used_at IS NULL OR invalidated_at IS NULL)
);

CREATE INDEX idx_password_reset_tokens_active_user
    ON password_reset_tokens (user_id, id)
    WHERE used_at IS NULL AND invalidated_at IS NULL;
