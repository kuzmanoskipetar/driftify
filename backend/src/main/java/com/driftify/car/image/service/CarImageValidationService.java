package com.driftify.car.image.service;

import com.driftify.car.image.model.CarImage;

public interface CarImageValidationService {
    CarImage getImageAndVerifyBelongsToCar(Long carId, Long imageId);
}
