package com.driftify.car.listing.service.impl;

import com.driftify.car.listing.exception.CarNotFoundException;
import com.driftify.exception.UnauthorizedOperationException;
import com.driftify.car.listing.model.Car;
import com.driftify.car.listing.repository.CarRepository;
import com.driftify.car.listing.service.CarValidationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CarValidationServiceImpl implements CarValidationService {

    private final CarRepository carRepository;

    @Override
    @Transactional(readOnly = true)
    public Car getCarOrThrow(Long carId) {
        return carRepository.findByIdAndDeletedAtIsNull(carId)
                .orElseThrow(() -> new CarNotFoundException(
                        "Car with ID: " + carId + " does not exist")
                );
    }

    @Override
    @Transactional(readOnly = true)
    public Car getActiveCarAndVerifyOwner(Long carId, Long userId) {
        Car car = getCarOrThrow(carId);

        verifyCarOwnership(car, userId);

        return car;
    }

    @Override
    @Transactional
    public Car getActiveCarForUpdateOrThrow(Long carId) {
        return carRepository.findActiveCarByIdForUpdate(carId)
                .orElseThrow(() -> new CarNotFoundException(
                        "Car with ID: " + carId + " does not exist")
                );
    }

    @Override
    @Transactional
    public Car getActiveCarForUpdateAndVerifyOwner(Long carId, Long userId) {
        Car car = getActiveCarForUpdateOrThrow(carId);

        verifyCarOwnership(car, userId);

        return car;
    }

    @Override
    @Transactional
    public Car getCarForUpdateOrThrow(Long carId) {
        return carRepository.findByIdForUpdate(carId)
                .orElseThrow(() -> new CarNotFoundException(
                        "Car with ID: " + carId + " does not exist")
                );
    }

    private void verifyCarOwnership(Car car, Long userId) {
        if (!car.getOwner().getId().equals(userId)) {
            throw new UnauthorizedOperationException("You do not own this car");
        }
    }
}
