ALTER TABLE users
    ADD COLUMN failed_login_attempts INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN locked_until TIMESTAMP(6) WITHOUT TIME ZONE;

ALTER TABLE users
    ADD CONSTRAINT ck_users_failed_login_attempts CHECK (
        failed_login_attempts >= 0
    );
