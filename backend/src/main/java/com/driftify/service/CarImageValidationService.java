package com.driftify.service;

import com.driftify.model.CarImage;

public interface CarImageValidationService {
    CarImage getImageAndVerifyBelongsToCar(Long carId, Long imageId);
}
