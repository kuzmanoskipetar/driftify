ALTER TABLE rental_status_history
    DROP CONSTRAINT ck_rental_status_history_cancellation;

ALTER TABLE rental_status_history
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
            new_status <> 'CANCELLED' AND
            cancellation_reason IS NULL AND
            cancellation_details IS NULL
        )
    );
