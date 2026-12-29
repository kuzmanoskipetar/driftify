-- Payment status is maintained in payments.status, not on the rental.
ALTER TABLE rentals
    DROP CONSTRAINT rentals_payment_status_check,
    DROP COLUMN payment_status;
