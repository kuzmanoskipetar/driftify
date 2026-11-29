ALTER TABLE rentals
    ADD COLUMN scheduled_pickup_at TIMESTAMP(6) WITHOUT TIME ZONE,
    ADD COLUMN scheduled_return_at TIMESTAMP(6) WITHOUT TIME ZONE;

UPDATE rentals
SET scheduled_pickup_at = start_date + TIME '14:00:00',
    scheduled_return_at = end_date + TIME '10:00:00';

ALTER TABLE rentals
    ALTER COLUMN scheduled_pickup_at SET NOT NULL,
    ALTER COLUMN scheduled_return_at SET NOT NULL,
    ADD CONSTRAINT ck_rentals_scheduled_period CHECK (
        scheduled_pickup_at < scheduled_return_at AND
        scheduled_pickup_at::date = start_date AND
        scheduled_return_at::date = end_date
    );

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
            'NO_SHOW'
        )
    );

ALTER TABLE rental_status_history
    DROP CONSTRAINT ck_rental_status_history_old_status,
    DROP CONSTRAINT ck_rental_status_history_new_status;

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
            'NO_SHOW'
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
            'NO_SHOW'
        )
    );

CREATE INDEX idx_rentals_no_show_candidates
    ON rentals (scheduled_return_at, id)
    WHERE status = 'APPROVED';
