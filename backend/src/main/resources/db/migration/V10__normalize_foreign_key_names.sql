ALTER TABLE cars
    RENAME CONSTRAINT fkqw4c8e6nqrvy3ti1xj8w8wyc9
        TO fk_cars_owner;

ALTER TABLE car_images
    RENAME CONSTRAINT fket593krc5137jxdk5cxdah2vd
        TO fk_car_images_car;

ALTER TABLE car_availability
    RENAME CONSTRAINT fk6830krpxxtivpll8f30t9htom
        TO fk_car_availability_car;

ALTER TABLE rentals
    RENAME CONSTRAINT fkb3vpbdnk78p1epicm7a7urvfh
        TO fk_rentals_car;

ALTER TABLE rentals
    RENAME CONSTRAINT fkifio6cht3fecproeq439t9mgl
        TO fk_rentals_renter;

ALTER TABLE car_reviews
    RENAME CONSTRAINT fk1ldt39mmdedg9n8oyj75jxlib
        TO fk_car_reviews_rental;

ALTER TABLE car_reviews
    RENAME CONSTRAINT fkd1isgfajhtdl8mgg29up6mofi
        TO fk_car_reviews_reviewer;

ALTER TABLE renter_reviews
    RENAME CONSTRAINT fk7u65bq1mf6oyn9p4m8c79pflw
        TO fk_renter_reviews_rental;

ALTER TABLE renter_reviews
    RENAME CONSTRAINT fkldkt01r5290ey7u0i2dwpjwhy
        TO fk_renter_reviews_reviewer;

ALTER TABLE tokens
    RENAME CONSTRAINT fk2dylsfo39lgjyqml2tbe0b0ss
        TO fk_tokens_user;