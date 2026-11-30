ALTER TABLE rentals
    DROP CONSTRAINT ck_rentals_status;

ALTER TABLE rentals
    ADD CONSTRAINT ck_rentals_status CHECK (
        status IN (
            'PENDING',
            'APPROVED',
            'REJECTED',
            'UNAVAILABLE',
            'EXPIRED',
            'PICKED_UP',
            'RETURNED',
            'COMPLETED',
            'CANCELLED',
            'NO_SHOW',
            'OWNER_NO_SHOW'
        )
    );

ALTER TABLE rental_status_history
    DROP CONSTRAINT ck_rental_status_history_old_status,
    DROP CONSTRAINT ck_rental_status_history_new_status,
    DROP CONSTRAINT ck_rental_status_history_cancellation;

ALTER TABLE rental_status_history
    ADD CONSTRAINT ck_rental_status_history_old_status CHECK (
        old_status IS NULL OR old_status IN (
            'PENDING',
            'APPROVED',
            'PICKED_UP',
            'RETURNED',
            'COMPLETED',
            'REJECTED',
            'CANCELLED',
            'UNAVAILABLE',
            'EXPIRED',
            'NO_SHOW',
            'OWNER_NO_SHOW'
        )
    ),
    ADD CONSTRAINT ck_rental_status_history_new_status CHECK (
        new_status IN (
            'PENDING',
            'APPROVED',
            'PICKED_UP',
            'RETURNED',
            'COMPLETED',
            'REJECTED',
            'CANCELLED',
            'UNAVAILABLE',
            'EXPIRED',
            'NO_SHOW',
            'OWNER_NO_SHOW'
        )
    ),
    ADD CONSTRAINT ck_rental_status_history_cancellation CHECK (
        (
            new_status = 'CANCELLED' AND
            cancellation_reason IN (
                'CHANGE_OF_PLANS',
                'VEHICLE_UNAVAILABLE',
                'SAFETY_CONCERN',
                'RENTER_NO_SHOW',
                'OTHER'
            )
        ) OR
        (
            new_status = 'OWNER_NO_SHOW' AND
            cancellation_reason = 'OWNER_NO_SHOW'
        ) OR
        (
            new_status NOT IN ('CANCELLED', 'OWNER_NO_SHOW') AND
            cancellation_reason IS NULL AND
            cancellation_details IS NULL
        )
    );

CREATE SEQUENCE owner_no_show_reports_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE owner_no_show_reports (
    id BIGINT NOT NULL,
    rental_id BIGINT NOT NULL,
    reporter_id BIGINT NOT NULL,
    status VARCHAR(50) NOT NULL,
    details VARCHAR(500) NOT NULL,
    reported_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    resolved_by_id BIGINT,
    resolution_details VARCHAR(500),
    resolved_at TIMESTAMP(6) WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_owner_no_show_reports PRIMARY KEY (id),
    CONSTRAINT uq_owner_no_show_reports_rental UNIQUE (rental_id),
    CONSTRAINT fk_owner_no_show_reports_rental
        FOREIGN KEY (rental_id) REFERENCES rentals (id),
    CONSTRAINT fk_owner_no_show_reports_reporter
        FOREIGN KEY (reporter_id) REFERENCES users (id),
    CONSTRAINT fk_owner_no_show_reports_resolver
        FOREIGN KEY (resolved_by_id) REFERENCES users (id),
    CONSTRAINT ck_owner_no_show_reports_status CHECK (
        status IN ('OPEN', 'CONFIRMED', 'REJECTED')
    ),
    CONSTRAINT ck_owner_no_show_reports_details CHECK (
        CHAR_LENGTH(BTRIM(details)) > 0
    ),
    CONSTRAINT ck_owner_no_show_reports_resolution CHECK (
        (
            status = 'OPEN' AND
            resolved_by_id IS NULL AND
            resolution_details IS NULL AND
            resolved_at IS NULL
        ) OR
        (
            status IN ('CONFIRMED', 'REJECTED') AND
            resolved_by_id IS NOT NULL AND
            resolution_details IS NOT NULL AND
            CHAR_LENGTH(BTRIM(resolution_details)) > 0 AND
            resolved_at IS NOT NULL
        )
    )
);

CREATE INDEX idx_owner_no_show_reports_queue
    ON owner_no_show_reports (status, reported_at, id);

CREATE INDEX idx_owner_no_show_reports_reporter_timeline
    ON owner_no_show_reports (reporter_id, reported_at DESC, id DESC);
