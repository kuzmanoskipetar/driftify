package com.driftify.service;

import java.time.LocalDate;

public interface CarAvailabilityValidationService {
    boolean isCarAvailable(Long carId, LocalDate startDate, LocalDate endDate);
}
