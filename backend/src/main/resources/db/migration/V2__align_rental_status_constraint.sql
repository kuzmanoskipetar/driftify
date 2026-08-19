UPDATE rentals
SET status = 'PICKED_UP'
WHERE status = 'IN_PROGRESS';

ALTER TABLE rentals
    DROP CONSTRAINT IF EXISTS rentals_status_check;

ALTER TABLE rentals
    ADD CONSTRAINT ck_rentals_status
        CHECK (
            status IN (
                       'PENDING',
                       'APPROVED',
                       'REJECTED',
                       'UNAVAILABLE',
                       'EXPIRED',
                       'PICKED_UP',
                       'RETURNED',
                       'COMPLETED',
                       'CANCELLED'
                )
            );