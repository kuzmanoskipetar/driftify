ALTER TABLE car_reviews
    DROP CONSTRAINT IF EXISTS uk5jhrppjyn3c3ib0oppl45r4gf,
    DROP CONSTRAINT IF EXISTS uk9s1jcpba5bjlpnh0w7a618ufl,
    DROP CONSTRAINT IF EXISTS uq_review_rental_reviewer;

ALTER TABLE car_reviews
    ADD CONSTRAINT uq_car_review_rental
        UNIQUE (rental_id);