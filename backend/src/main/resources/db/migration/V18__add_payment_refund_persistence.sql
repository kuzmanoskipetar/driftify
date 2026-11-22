CREATE SEQUENCE payment_refunds_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE payment_refunds
(
    id                 BIGINT                         NOT NULL,
    payment_id         BIGINT                         NOT NULL,
    provider           VARCHAR(50)                    NOT NULL,
    provider_refund_id VARCHAR(255),
    status             VARCHAR(255)                   NOT NULL,
    amount             NUMERIC(12, 2)                 NOT NULL,
    currency           VARCHAR(3)                     NOT NULL,
    initiated_at       TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    status_updated_at  TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    completed_at       TIMESTAMP(6) WITHOUT TIME ZONE,
    version            BIGINT                         NOT NULL DEFAULT 0,

    CONSTRAINT payment_refunds_pkey
        PRIMARY KEY (id),

    CONSTRAINT uq_payment_refunds_provider_reference
        UNIQUE (provider, provider_refund_id),

    CONSTRAINT fk_payment_refunds_payment
        FOREIGN KEY (payment_id)
            REFERENCES payments (id),

    CONSTRAINT ck_payment_refunds_provider
        CHECK (provider IN ('STRIPE')),

    CONSTRAINT ck_payment_refunds_provider_refund_id_not_blank
        CHECK (
            provider_refund_id IS NULL
                OR CHAR_LENGTH(BTRIM(provider_refund_id)) > 0
            ),

    CONSTRAINT ck_payment_refunds_status
        CHECK (
            status IN (
                       'REQUESTED',
                       'PENDING',
                       'REQUIRES_ACTION',
                       'SUCCEEDED',
                       'FAILED',
                       'CANCELLED'
                )
            ),

    CONSTRAINT ck_payment_refunds_provider_reference_consistency
        CHECK (
            (status = 'REQUESTED' AND provider_refund_id IS NULL)
                OR
            (status IN ('PENDING', 'REQUIRES_ACTION', 'SUCCEEDED', 'CANCELLED') AND provider_refund_id IS NOT NULL)
                OR
            status = 'FAILED'
            ),

    CONSTRAINT ck_payment_refunds_amount_positive
        CHECK (amount > 0),

    CONSTRAINT ck_payment_refunds_currency
        CHECK (currency IN ('EUR')),

    CONSTRAINT ck_payment_refunds_completion_consistency
        CHECK (
            (status IN ('SUCCEEDED', 'FAILED', 'CANCELLED') AND completed_at IS NOT NULL)
                OR
            (status IN ('REQUESTED', 'PENDING', 'REQUIRES_ACTION') AND completed_at IS NULL)
            ),

    CONSTRAINT ck_payment_refunds_version_non_negative
        CHECK (version >= 0)
);

CREATE INDEX idx_payment_refunds_payment
    ON payment_refunds (payment_id);
