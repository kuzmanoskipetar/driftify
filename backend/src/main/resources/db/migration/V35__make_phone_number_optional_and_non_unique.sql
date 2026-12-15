ALTER TABLE users
    DROP CONSTRAINT IF EXISTS uq_users_phone_number,
    ALTER COLUMN phone_number DROP NOT NULL,
    DROP COLUMN is_phone_number_verified;
