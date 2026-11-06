CREATE SEQUENCE processed_payment_webhook_events_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE processed_payment_webhook_events
(
    id                BIGINT                      NOT NULL,
    provider          VARCHAR(50)                 NOT NULL,
    provider_event_id VARCHAR(255)                NOT NULL,
    payment_id        BIGINT                      NOT NULL,
    processed_at      TIMESTAMP(6) WITH TIME ZONE NOT NULL,

    CONSTRAINT processed_payment_webhook_events_pkey
        PRIMARY KEY (id),

    CONSTRAINT uq_processed_payment_webhook_events_provider_event
        UNIQUE (provider, provider_event_id),

    CONSTRAINT fk_processed_payment_webhook_events_payment
        FOREIGN KEY (payment_id)
            REFERENCES payments (id),

    CONSTRAINT ck_processed_payment_webhook_events_provider
        CHECK (provider IN ('STRIPE')),

    CONSTRAINT ck_processed_payment_webhook_events_event_id_not_blank
        CHECK (CHAR_LENGTH(BTRIM(provider_event_id)) > 0)
);

CREATE INDEX idx_processed_payment_webhook_events_payment
    ON processed_payment_webhook_events (payment_id);