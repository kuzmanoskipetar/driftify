package com.driftify.car.service;

import com.driftify.car.model.Car;

public interface CarValidationService {
    Car getCarOrThrow(Long carId);

    Car getActiveCarForUpdateOrThrow(Long carId);

    Car getActiveCarAndVerifyOwner(Long carId, Long userId);

    Car getActiveCarForUpdateAndVerifyOwner(Long carId, Long userId);

    Car getCarForUpdateOrThrow(Long carId);
}
