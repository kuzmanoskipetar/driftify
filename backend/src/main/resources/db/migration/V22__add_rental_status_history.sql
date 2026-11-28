CREATE SEQUENCE rental_status_history_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE rental_status_history (
    id BIGINT NOT NULL,
    rental_id BIGINT NOT NULL,
    old_status VARCHAR(255),
    new_status VARCHAR(255) NOT NULL,
    actor_type VARCHAR(255) NOT NULL,
    actor_user_id BIGINT,
    cancellation_reason VARCHAR(255),
    cancellation_details VARCHAR(500),
    transitioned_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
    CONSTRAINT pk_rental_status_history PRIMARY KEY (id),
    CONSTRAINT fk_rental_status_history_rental
        FOREIGN KEY (rental_id) REFERENCES rentals (id),
    CONSTRAINT fk_rental_status_history_actor_user
        FOREIGN KEY (actor_user_id) REFERENCES users (id),
    CONSTRAINT ck_rental_status_history_old_status CHECK (
        old_status IS NULL OR old_status IN (
            'PENDING',
            'APPROVED',
            'PICKED_UP',
            'RETURNED',
            'COMPLETED',
            'REJECTED',
            'CANCELLED',
            'UNAVAILABLE',
            'EXPIRED'
        )
    ),
    CONSTRAINT ck_rental_status_history_new_status CHECK (
        new_status IN (
            'PENDING',
            'APPROVED',
            'PICKED_UP',
            'RETURNED',
            'COMPLETED',
            'REJECTED',
            'CANCELLED',
            'UNAVAILABLE',
            'EXPIRED'
        )
    ),
    CONSTRAINT ck_rental_status_history_actor CHECK (
        (actor_type = 'USER' AND actor_user_id IS NOT NULL) OR
        (actor_type = 'SYSTEM' AND actor_user_id IS NULL)
    ),
    CONSTRAINT ck_rental_status_history_cancellation CHECK (
        (
            new_status = 'CANCELLED' AND
            cancellation_reason IN (
                'CHANGE_OF_PLANS',
                'VEHICLE_UNAVAILABLE',
                'SAFETY_CONCERN',
                'OTHER'
            )
        ) OR
        (
            new_status <> 'CANCELLED' AND
            cancellation_reason IS NULL AND
            cancellation_details IS NULL
        )
    ),
    CONSTRAINT ck_rental_status_history_cancellation_details CHECK (
        cancellation_details IS NULL OR CHAR_LENGTH(BTRIM(cancellation_details)) > 0
    )
);

CREATE INDEX idx_rental_status_history_timeline
    ON rental_status_history (rental_id, transitioned_at, id);
