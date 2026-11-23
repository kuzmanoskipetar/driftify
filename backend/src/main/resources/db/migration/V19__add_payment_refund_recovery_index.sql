CREATE INDEX idx_payment_refunds_recovery_candidates
    ON payment_refunds (initiated_at, id)
    WHERE status = 'REQUESTED'
      AND provider_refund_id IS NULL;
