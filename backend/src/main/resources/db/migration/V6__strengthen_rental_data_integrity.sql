ALTER TABLE rentals
    DROP CONSTRAINT IF EXISTS rentals_total_days_check;

ALTER TABLE rentals
    ALTER COLUMN created_at SET NOT NULL;

ALTER TABLE rentals
    ADD CONSTRAINT ck_rentals_date_range
        CHECK (start_date < end_date),
    ADD CONSTRAINT ck_rentals_total_days_positive
        CHECK (total_days > 0),
    ADD CONSTRAINT ck_rentals_total_days_match_dates
        CHECK (total_days = end_date - start_date),
    ADD CONSTRAINT ck_rentals_daily_rate_positive
        CHECK (daily_rate > 0),
    ADD CONSTRAINT ck_rentals_total_price_positive
        CHECK (total_price > 0);