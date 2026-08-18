-- Driftify baseline schema.
--
-- This migration represents the schema that existed when Flyway was
-- introduced. Existing databases are baselined at version 1 and skip this
-- script. Fresh databases execute it before later corrective migrations.

CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- =========================================================
-- Sequences
-- =========================================================

CREATE SEQUENCE car_availability_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE SEQUENCE car_images_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE SEQUENCE car_reviews_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE SEQUENCE cars_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE SEQUENCE rentals_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE SEQUENCE renter_reviews_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE SEQUENCE reviews_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE SEQUENCE roles_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE SEQUENCE tokens_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE SEQUENCE users_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

-- =========================================================
-- Tables without foreign keys
-- =========================================================

CREATE TABLE users (
                       id BIGINT NOT NULL,
                       created_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
                       email VARCHAR(255) NOT NULL,
                       first_name VARCHAR(255) NOT NULL,
                       is_email_verified BOOLEAN NOT NULL,
                       is_phone_number_verified BOOLEAN NOT NULL,
                       last_name VARCHAR(255) NOT NULL,
                       password VARCHAR(255) NOT NULL,
                       phone_number VARCHAR(255) NOT NULL,
                       profile_pictureurl VARCHAR(255),
                       updated_at TIMESTAMP(6) WITHOUT TIME ZONE,
                       username VARCHAR(255) NOT NULL,

                       CONSTRAINT users_pkey PRIMARY KEY (id),
                       CONSTRAINT uk6dotkott2kjsp8vw4d0m25fb7 UNIQUE (email),
                       CONSTRAINT uk9q63snka3mdh91as4io72espi UNIQUE (phone_number),
                       CONSTRAINT ukr43af9ap4edm43mmtq01oddj6 UNIQUE (username)
);

CREATE TABLE roles (
                       id BIGINT NOT NULL,
                       name VARCHAR(255) NOT NULL,

                       CONSTRAINT roles_pkey PRIMARY KEY (id),
                       CONSTRAINT ukofx66keruapi6vyqpv6f2or37 UNIQUE (name),
                       CONSTRAINT roles_name_check CHECK (
                           name IN ('ROLE_USER', 'ROLE_ADMIN')
                           )
);

-- =========================================================
-- Car tables
-- =========================================================

CREATE TABLE cars (
                      id BIGINT NOT NULL,
                      additional_features JSONB NOT NULL,
                      brand VARCHAR(255) NOT NULL,
                      category VARCHAR(255) NOT NULL,
                      created_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
                      daily_rate NUMERIC(38, 2) NOT NULL,
                      description TEXT,
                      first_registration DATE NOT NULL,
                      fuel_consumption DOUBLE PRECISION NOT NULL,
                      fuel_type VARCHAR(255) NOT NULL,
                      mileage INTEGER NOT NULL,
                      model VARCHAR(255) NOT NULL,
                      number_of_doors INTEGER NOT NULL,
                      seating_capacity INTEGER NOT NULL,
                      transmission VARCHAR(255) NOT NULL,
                      updated_at TIMESTAMP(6) WITHOUT TIME ZONE,
                      user_id BIGINT NOT NULL,
                      average_rating DOUBLE PRECISION DEFAULT 0.0 NOT NULL,
                      review_count BIGINT DEFAULT 0 NOT NULL,
                      number VARCHAR(255),
                      postal_code VARCHAR(255),
                      street VARCHAR(255),
                      city VARCHAR(255) NOT NULL,
                      country VARCHAR(255) NOT NULL,
                      deleted_at TIMESTAMP(6) WITHOUT TIME ZONE,

                      CONSTRAINT cars_pkey PRIMARY KEY (id),

                      CONSTRAINT cars_fuel_type_check CHECK (
                          fuel_type IN (
                                        'PETROL',
                                        'DIESEL',
                                        'ELECTRIC',
                                        'HYBRID',
                                        'HYDROGEN',
                                        'LPG',
                                        'CNG'
                              )
                          ),

                      CONSTRAINT cars_transmission_check CHECK (
                          transmission IN (
                                           'MANUAL',
                                           'AUTOMATIC',
                                           'SEMI_AUTOMATIC',
                                           'CVT',
                                           'DUAL_CLUTCH'
                              )
                          )
);

CREATE TABLE car_images (
                            id BIGINT NOT NULL,
                            created_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
                            car_id BIGINT NOT NULL,
                            primary_image BOOLEAN NOT NULL,
                            content_type VARCHAR(255) NOT NULL,
                            data OID NOT NULL,
                            size BIGINT NOT NULL,

                            CONSTRAINT car_images_pkey PRIMARY KEY (id)
);

CREATE TABLE car_availability (
                                  id BIGINT NOT NULL,
                                  created_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
                                  reason VARCHAR(255) NOT NULL,
                                  unavailable_date DATE NOT NULL,
                                  car_id BIGINT NOT NULL,

                                  CONSTRAINT car_availability_pkey PRIMARY KEY (id),

                                  CONSTRAINT car_availability_reason_check CHECK (
                                      reason IN (
                                                 'RENTED',
                                                 'MAINTENANCE',
                                                 'PERSONAL_USE',
                                                 'OTHER'
                                          )
                                      ),

                                  CONSTRAINT uq_car_unavailable_date
                                      UNIQUE (car_id, unavailable_date)
);

-- =========================================================
-- Rental and review tables
-- =========================================================

CREATE TABLE rentals (
                         id BIGINT NOT NULL,
                         created_at TIMESTAMP(6) WITHOUT TIME ZONE,
                         daily_rate NUMERIC(38, 2) NOT NULL,
                         end_date DATE NOT NULL,
                         payment_status VARCHAR(255) NOT NULL,
                         start_date DATE NOT NULL,
                         status VARCHAR(255) NOT NULL,
                         total_days BIGINT NOT NULL,
                         total_price NUMERIC(38, 2) NOT NULL,
                         car_id BIGINT NOT NULL,
                         renter_id BIGINT NOT NULL,
                         status_updated_at TIMESTAMP(6) WITHOUT TIME ZONE,
                         completed_at TIMESTAMP(6) WITHOUT TIME ZONE,
                         picked_up_at TIMESTAMP(6) WITHOUT TIME ZONE,
                         returned_at TIMESTAMP(6) WITHOUT TIME ZONE,

                         CONSTRAINT rentals_pkey PRIMARY KEY (id),

                         CONSTRAINT rentals_payment_status_check CHECK (
                             payment_status IN (
                                                'PENDING',
                                                'COMPLETED',
                                                'FAILED'
                                 )
                             ),

                         CONSTRAINT rentals_status_check CHECK (
                             status IN (
                                        'PENDING',
                                        'APPROVED',
                                        'REJECTED',
                                        'PICKED_UP',
                                        'IN_PROGRESS',
                                        'RETURNED',
                                        'COMPLETED',
                                        'CANCELLED'
                                 )
                             ),

                         CONSTRAINT rentals_total_days_check CHECK (
                             total_days >= 1
                             )
);

CREATE TABLE car_reviews (
                             id BIGINT NOT NULL,
                             comment TEXT,
                             created_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
                             rating INTEGER NOT NULL,
                             rental_id BIGINT NOT NULL,
                             reviewer_id BIGINT NOT NULL,

                             CONSTRAINT reviews_pkey PRIMARY KEY (id),

                             CONSTRAINT reviews_rating_check CHECK (
                                 rating >= 1 AND rating <= 5
                                 ),

                             CONSTRAINT uk5jhrppjyn3c3ib0oppl45r4gf
                                 UNIQUE (rental_id, reviewer_id),

                             CONSTRAINT uk9s1jcpba5bjlpnh0w7a618ufl
                                 UNIQUE (rental_id),

                             CONSTRAINT uq_review_rental_reviewer
                                 UNIQUE (rental_id, reviewer_id)
);

CREATE TABLE renter_reviews (
                                id BIGINT NOT NULL,
                                comment TEXT,
                                created_at TIMESTAMP(6) WITHOUT TIME ZONE NOT NULL,
                                rating INTEGER NOT NULL,
                                rental_id BIGINT NOT NULL,
                                reviewer_id BIGINT NOT NULL,

                                CONSTRAINT renter_reviews_pkey PRIMARY KEY (id),

                                CONSTRAINT renter_reviews_rating_check CHECK (
                                    rating >= 1 AND rating <= 5
                                    ),

                                CONSTRAINT uq_renter_review_rental
                                    UNIQUE (rental_id)
);

-- =========================================================
-- Authentication-related tables
-- =========================================================

CREATE TABLE tokens (
                        id BIGINT NOT NULL,
                        created_at TIMESTAMP(6) WITHOUT TIME ZONE,
                        expires_at TIMESTAMP(6) WITHOUT TIME ZONE,
                        token VARCHAR(255),
                        validated_at TIMESTAMP(6) WITHOUT TIME ZONE,
                        user_id BIGINT NOT NULL,

                        CONSTRAINT tokens_pkey PRIMARY KEY (id),
                        CONSTRAINT ukna3v9f8s7ucnj16tylrs822qj UNIQUE (token)
);

CREATE TABLE user_roles (
                            user_id BIGINT NOT NULL,
                            role_id BIGINT NOT NULL
);

-- =========================================================
-- Indexes
-- =========================================================

CREATE INDEX idx_car_availability
    ON car_availability (car_id, unavailable_date);

CREATE INDEX trgm_idx_city
    ON cars
        USING GIN (city gin_trgm_ops);

CREATE INDEX trgm_idx_country
    ON cars
        USING GIN (country gin_trgm_ops);

-- =========================================================
-- Foreign keys
-- =========================================================

ALTER TABLE cars
    ADD CONSTRAINT fkqw4c8e6nqrvy3ti1xj8w8wyc9
        FOREIGN KEY (user_id)
            REFERENCES users (id);

ALTER TABLE car_images
    ADD CONSTRAINT fket593krc5137jxdk5cxdah2vd
        FOREIGN KEY (car_id)
            REFERENCES cars (id);

ALTER TABLE car_availability
    ADD CONSTRAINT fk6830krpxxtivpll8f30t9htom
        FOREIGN KEY (car_id)
            REFERENCES cars (id);

ALTER TABLE rentals
    ADD CONSTRAINT fkb3vpbdnk78p1epicm7a7urvfh
        FOREIGN KEY (car_id)
            REFERENCES cars (id);

ALTER TABLE rentals
    ADD CONSTRAINT fkifio6cht3fecproeq439t9mgl
        FOREIGN KEY (renter_id)
            REFERENCES users (id);

ALTER TABLE car_reviews
    ADD CONSTRAINT fk1ldt39mmdedg9n8oyj75jxlib
        FOREIGN KEY (rental_id)
            REFERENCES rentals (id);

ALTER TABLE car_reviews
    ADD CONSTRAINT fkd1isgfajhtdl8mgg29up6mofi
        FOREIGN KEY (reviewer_id)
            REFERENCES users (id);

ALTER TABLE renter_reviews
    ADD CONSTRAINT fk7u65bq1mf6oyn9p4m8c79pflw
        FOREIGN KEY (rental_id)
            REFERENCES rentals (id);

ALTER TABLE renter_reviews
    ADD CONSTRAINT fkldkt01r5290ey7u0i2dwpjwhy
        FOREIGN KEY (reviewer_id)
            REFERENCES users (id);

ALTER TABLE tokens
    ADD CONSTRAINT fk2dylsfo39lgjyqml2tbe0b0ss
        FOREIGN KEY (user_id)
            REFERENCES users (id);

ALTER TABLE user_roles
    ADD CONSTRAINT fkh8ciramu9cc9q3qcqiv4ue8a6
        FOREIGN KEY (role_id)
            REFERENCES roles (id);

ALTER TABLE user_roles
    ADD CONSTRAINT fkhfh9dx7w3ubf1co1vdev94g3f
        FOREIGN KEY (user_id)
            REFERENCES users (id);