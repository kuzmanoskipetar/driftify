ALTER TABLE car_images
    ALTER COLUMN data DROP NOT NULL,
    ADD COLUMN storage_key VARCHAR(512),
    ADD COLUMN url         TEXT;

ALTER TABLE car_images
    ADD CONSTRAINT ck_car_images_storage_location
        CHECK (
            (
                data IS NOT NULL
                    AND storage_key IS NULL
                    AND url IS NULL
                )
                OR
            (
                data IS NULL
                    AND storage_key IS NOT NULL
                    AND CHAR_LENGTH(BTRIM(storage_key)) > 0
                    AND url IS NOT NULL
                    AND CHAR_LENGTH(BTRIM(url)) > 0
                )
            ),
    ADD CONSTRAINT uq_car_images_storage_key
        UNIQUE (storage_key);
