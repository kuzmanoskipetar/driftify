DO
$$
    BEGIN
        IF EXISTS (
            SELECT 1
            FROM car_images
            WHERE data IS NOT NULL
               OR storage_key IS NULL
               OR CHAR_LENGTH(BTRIM(storage_key)) = 0
               OR url IS NULL
               OR CHAR_LENGTH(BTRIM(url)) = 0
        ) THEN
            RAISE EXCEPTION
                'External image storage cannot be finalized because incomplete image rows remain';
        END IF;
    END
$$;

ALTER TABLE car_images
    DROP CONSTRAINT ck_car_images_storage_location;

ALTER TABLE car_images
    ALTER COLUMN storage_key SET NOT NULL,
    ALTER COLUMN url SET NOT NULL,
    DROP COLUMN data;

ALTER TABLE car_images
    ADD CONSTRAINT ck_car_images_storage_key_not_blank
        CHECK (CHAR_LENGTH(BTRIM(storage_key)) > 0),
    ADD CONSTRAINT ck_car_images_url_not_blank
        CHECK (CHAR_LENGTH(BTRIM(url)) > 0);