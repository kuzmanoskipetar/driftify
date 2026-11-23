ALTER TABLE payment_refunds
    ADD COLUMN provider_status_checked_at TIMESTAMP(6) WITHOUT TIME ZONE;

CREATE INDEX idx_payment_refunds_reconciliation_candidates
    ON payment_refunds (
        (COALESCE(provider_status_checked_at, status_updated_at)),
        id
    )
    WHERE status IN ('PENDING', 'REQUIRES_ACTION')
      AND provider_refund_id IS NOT NULL;
