UPDATE users
SET username = LOWER(BTRIM(username)),
    email = LOWER(BTRIM(email)),
    phone_number = BTRIM(phone_number);

ALTER TABLE users
    DROP CONSTRAINT IF EXISTS uk6dotkott2kjsp8vw4d0m25fb7,
    DROP CONSTRAINT IF EXISTS uk9q63snka3mdh91as4io72espi,
    DROP CONSTRAINT IF EXISTS ukr43af9ap4edm43mmtq01oddj6;

ALTER TABLE users
    ADD CONSTRAINT uq_users_email
        UNIQUE (email),
    ADD CONSTRAINT uq_users_phone_number
        UNIQUE (phone_number),
    ADD CONSTRAINT uq_users_username
        UNIQUE (username);