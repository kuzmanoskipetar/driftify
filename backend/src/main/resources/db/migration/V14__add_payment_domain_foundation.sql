CREATE SEQUENCE payments_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE payments
(
    id                  BIGINT                         NOT NULL,
    rental_id           BIGINT                         NOT NULL,
    status              VARCHAR(255)                   NOT NULL,
    currency            VARCHAR(3)                     NOT NULL,
    gross_amount        NUMERIC(12, 2)                 NOT NULL,
    platform_fee_amount NUMERIC(12, 2)                 NOT NULL,
    owner_amount        NUMERIC(12, 2)                 NOT NULL,
    refunded_amount     NUMERIC(12, 2)                 NOT NULL DEFAULT 0,
    payment_due_at      TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    created_at          TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    status_updated_at   TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    paid_at             TIMESTAMP(6) WITHOUT TIME ZONE,
    cancelled_at        TIMESTAMP(6) WITHOUT TIME ZONE,
    refunded_at         TIMESTAMP(6) WITHOUT TIME ZONE,
    version             BIGINT                         NOT NULL DEFAULT 0,

    CONSTRAINT payments_pkey
        PRIMARY KEY (id),

    CONSTRAINT uq_payments_rental
        UNIQUE (rental_id),

    CONSTRAINT fk_payments_rental
        FOREIGN KEY (rental_id)
            REFERENCES rentals (id),

    CONSTRAINT ck_payments_status
        CHECK (
            status IN (
                       'REQUIRES_PAYMENT',
                       'PROCESSING',
                       'SUCCEEDED',
                       'CANCELLED',
                       'REFUND_PENDING',
                       'PARTIALLY_REFUNDED',
                       'REFUNDED'
                )
            ),

    CONSTRAINT ck_payments_currency
        CHECK (currency IN ('EUR')),

    CONSTRAINT ck_payments_gross_amount_positive
        CHECK (gross_amount > 0),

    CONSTRAINT ck_payments_platform_fee_non_negative
        CHECK (platform_fee_amount >= 0),

    CONSTRAINT ck_payments_owner_amount_positive
        CHECK (owner_amount > 0),

    CONSTRAINT ck_payments_amount_breakdown
        CHECK (gross_amount = platform_fee_amount + owner_amount),

    CONSTRAINT ck_payments_refunded_amount_range
        CHECK (refunded_amount >= 0 AND refunded_amount <= gross_amount),

    CONSTRAINT ck_payments_payment_deadline
        CHECK (payment_due_at > created_at),

    CONSTRAINT ck_payments_version_non_negative
        CHECK (version >= 0)
);