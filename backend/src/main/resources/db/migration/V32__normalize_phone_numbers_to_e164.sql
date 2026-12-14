UPDATE users
SET phone_number = REGEXP_REPLACE(phone_number, '[^0-9+]', '', 'g')
WHERE phone_number ~ '^\+[0-9 ()./-]+$';

ALTER TABLE users
    ADD CONSTRAINT ck_users_phone_number_e164
        CHECK (phone_number ~ '^\+[1-9][0-9]{1,14}$');
