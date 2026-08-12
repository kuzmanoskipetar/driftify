package com.driftify.service;

import com.driftify.model.Car;

public interface CarValidationService {
    Car getCarOrThrow(Long carId);

    Car getActiveCarForUpdateOrThrow(Long carId);

    Car getActiveCarForUpdateAndVerifyOwner(Long carId, Long userId);
}