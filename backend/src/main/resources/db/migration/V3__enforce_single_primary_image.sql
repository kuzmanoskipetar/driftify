CREATE UNIQUE INDEX uq_car_images_one_primary_per_car
    ON car_images (car_id)
    WHERE primary_image = true;