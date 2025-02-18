package com.driftify.service.imple;

import com.driftify.exception.InvalidDateRangeException;
import com.driftify.repository.CarAvailabilityRepository;
import com.driftify.service.CarAvailabilityValidationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class CarAvailabilityValidationServiceImpl implements CarAvailabilityValidationService {

    private final CarAvailabilityRepository carAvailabilityRepository;

    @Override
    @Transactional(readOnly = true)
    public boolean isCarAvailable(Long carId, LocalDate startDate, LocalDate endDate) {
        validateDateRange(startDate, endDate);
        return !carAvailabilityRepository.existsByCarIdAndUnavailableDateBetween(carId, startDate, endDate);
    }

    private void validateDateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate.isAfter(endDate)) {
            throw new InvalidDateRangeException("Start date must be before end date");
        }

        if (endDate.isBefore(LocalDate.now())) {
            throw new InvalidDateRangeException("Cannot mark past dates as unavailable");
        }
    }
}
