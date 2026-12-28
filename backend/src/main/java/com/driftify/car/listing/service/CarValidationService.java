package com.driftify.car.listing.service;

import com.driftify.car.listing.model.Car;

public interface CarValidationService {
    Car getCarOrThrow(Long carId);

    Car getActiveCarForUpdateOrThrow(Long carId);

    Car getActiveCarAndVerifyOwner(Long carId, Long userId);

    Car getActiveCarForUpdateAndVerifyOwner(Long carId, Long userId);

    Car getCarForUpdateOrThrow(Long carId);
}
