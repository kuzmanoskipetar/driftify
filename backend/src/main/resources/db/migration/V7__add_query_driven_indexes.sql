CREATE INDEX idx_rentals_renter_status
    ON rentals (renter_id, status);

CREATE INDEX idx_rentals_car_status_dates
    ON rentals (car_id, status, start_date, end_date);

CREATE INDEX idx_rentals_status_start_date
    ON rentals (status, start_date);

CREATE INDEX idx_cars_owner
    ON cars (user_id);

CREATE INDEX idx_car_images_car
    ON car_images (car_id);

CREATE INDEX idx_car_reviews_reviewer
    ON car_reviews (reviewer_id);

CREATE INDEX idx_renter_reviews_reviewer
    ON renter_reviews (reviewer_id);

CREATE INDEX idx_car_availability_date
    ON car_availability (unavailable_date);

DROP INDEX IF EXISTS idx_car_availability;