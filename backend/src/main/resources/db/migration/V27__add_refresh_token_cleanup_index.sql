CREATE INDEX idx_refresh_tokens_cleanup
    ON refresh_tokens (expires_at, id);
