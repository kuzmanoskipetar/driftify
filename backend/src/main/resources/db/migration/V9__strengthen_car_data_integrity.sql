ALTER TABLE cars
    ADD CONSTRAINT ck_cars_mileage_nonnegative
        CHECK (mileage >= 0),
    ADD CONSTRAINT ck_cars_seating_capacity
        CHECK (seating_capacity BETWEEN 1 AND 10),
    ADD CONSTRAINT ck_cars_number_of_doors
        CHECK (number_of_doors BETWEEN 2 AND 5),
    ADD CONSTRAINT ck_cars_fuel_consumption_nonnegative
        CHECK (fuel_consumption >= 0),
    ADD CONSTRAINT ck_cars_daily_rate_positive
        CHECK (daily_rate > 0),
    ADD CONSTRAINT ck_cars_average_rating
        CHECK (average_rating BETWEEN 0 AND 5),
    ADD CONSTRAINT ck_cars_review_count_nonnegative
        CHECK (review_count >= 0),
    ADD CONSTRAINT ck_cars_rating_statistics
        CHECK (
            (review_count = 0 AND average_rating = 0)
                OR
            (review_count > 0 AND average_rating >= 1)
            );