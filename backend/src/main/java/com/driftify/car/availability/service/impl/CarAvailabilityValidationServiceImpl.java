package com.driftify.car.availability.service.impl;

import com.driftify.car.availability.exception.InvalidDateRangeException;
import com.driftify.car.availability.repository.CarAvailabilityRepository;
import com.driftify.car.availability.service.CarAvailabilityValidationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class CarAvailabilityValidationServiceImpl implements CarAvailabilityValidationService {

    private final CarAvailabilityRepository carAvailabilityRepository;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public boolean isCarAvailable(Long carId, LocalDate startDate, LocalDate endDate) {
        validateDateRange(startDate, endDate);
        return !carAvailabilityRepository.existsUnavailableDateForCarInPeriod(carId, startDate, endDate);
    }

    private void validateDateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new InvalidDateRangeException("Start date and end date are required.");
        }

        if (!startDate.isBefore(endDate)) {
            throw new InvalidDateRangeException("End date must be after start date.");
        }

        if (startDate.isBefore(LocalDate.now(clock))) {
            throw new InvalidDateRangeException("Start date cannot be in the past.");
        }
    }
}
