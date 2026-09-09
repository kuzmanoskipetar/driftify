ALTER TABLE users
    ADD CONSTRAINT ck_users_username_canonical
        CHECK (username = LOWER(BTRIM(username)) AND username <> ''),
    ADD CONSTRAINT ck_users_email_canonical
        CHECK (email = LOWER(BTRIM(email)) AND email <> ''),
    ADD CONSTRAINT ck_users_phone_number_trimmed
        CHECK (phone_number = BTRIM(phone_number) AND phone_number <> '');

ALTER TABLE roles
    DROP CONSTRAINT IF EXISTS ukofx66keruapi6vyqpv6f2or37;

ALTER TABLE roles
    ADD CONSTRAINT uq_roles_name
        UNIQUE (name);

ALTER TABLE car_images
    ADD CONSTRAINT ck_car_images_size_positive
        CHECK (size > 0),
    ADD CONSTRAINT ck_car_images_content_type_not_blank
        CHECK (CHAR_LENGTH(BTRIM(content_type)) > 0);