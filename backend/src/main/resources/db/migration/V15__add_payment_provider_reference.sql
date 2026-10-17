ALTER TABLE payments
    ADD COLUMN provider             VARCHAR(50),
    ADD COLUMN provider_payment_id  VARCHAR(255),
    ADD COLUMN payment_initiated_at TIMESTAMP(6) WITHOUT TIME ZONE;

ALTER TABLE payments
    ADD CONSTRAINT ck_payments_provider
        CHECK (
            provider IS NULL
                OR provider IN ('STRIPE')
            ),

    ADD CONSTRAINT ck_payments_provider_reference_consistency
        CHECK (
            (
                provider IS NULL
                    AND provider_payment_id IS NULL
                    AND payment_initiated_at IS NULL
                )
                OR
            (
                provider IS NOT NULL
                    AND provider_payment_id IS NOT NULL
                    AND payment_initiated_at IS NOT NULL
                )
            ),

    ADD CONSTRAINT uq_payments_provider_reference
        UNIQUE (provider, provider_payment_id);