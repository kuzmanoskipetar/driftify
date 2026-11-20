CREATE INDEX idx_payments_expiration_candidates
    ON payments (payment_due_at, id)
    WHERE status = 'REQUIRES_PAYMENT';
