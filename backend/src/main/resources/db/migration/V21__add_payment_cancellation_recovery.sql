ALTER TABLE payments
    ADD COLUMN provider_cancellation_checked_at TIMESTAMP(6) WITHOUT TIME ZONE,
    ADD COLUMN provider_cancelled_at TIMESTAMP(6) WITHOUT TIME ZONE;

CREATE INDEX idx_payments_provider_cancellation_candidates
    ON payments (
        (COALESCE(provider_cancellation_checked_at, cancelled_at)),
        id
    )
    WHERE status = 'CANCELLED'
      AND provider_payment_id IS NOT NULL
      AND provider_cancelled_at IS NULL;
