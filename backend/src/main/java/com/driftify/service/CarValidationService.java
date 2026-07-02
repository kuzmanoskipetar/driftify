package com.driftify.service;

import com.driftify.model.Car;

public interface CarValidationService {
    Car getCarOrThrow(Long carId);

    Car getCarAndVerifyOwner(Long carId, Long userId);
}