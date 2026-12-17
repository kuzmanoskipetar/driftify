package com.driftify.service;

import com.driftify.model.dto.CarAvailabilityRequestDTO;
import com.driftify.model.dto.CarAvailabilityResponseDTO;
import com.driftify.model.dto.CarAvailabilityConflictPreviewResponseDTO;

import java.time.LocalDate;
import java.util.List;

public interface CarAvailabilityService {
    CarAvailabilityConflictPreviewResponseDTO previewBlockConflicts(Long carId, Long userId, CarAvailabilityRequestDTO requestDTO);

    List<CarAvailabilityResponseDTO> blockCarDates(Long carId, Long userId, CarAvailabilityRequestDTO requestDTO);

    void blockCarDatesForRental(Long carId, LocalDate startDate, LocalDate endDate);

    void unblockCarDates(Long carId, Long userId, LocalDate startDate, LocalDate endDate);

    void unblockCarDatesInternal(Long carId, LocalDate startDate, LocalDate endDate);
}
