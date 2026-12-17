package com.driftify.service;

import com.driftify.model.dto.CarAvailabilityBlockResponseDTO;
import com.driftify.model.dto.CarAvailabilityConflictPreviewResponseDTO;
import com.driftify.model.dto.CarAvailabilityRequestDTO;
import com.driftify.model.dto.AvailabilityConflictRentalResponseDTO;
import org.springframework.data.domain.Page;

import java.time.LocalDate;

public interface CarAvailabilityService {
    CarAvailabilityConflictPreviewResponseDTO previewBlockConflicts(Long carId, Long userId, CarAvailabilityRequestDTO requestDTO);

    Page<AvailabilityConflictRentalResponseDTO> getBlockConflictDetails(Long carId, Long userId, CarAvailabilityRequestDTO requestDTO, int page, int size);

    CarAvailabilityBlockResponseDTO blockCarDates(Long carId, Long userId, CarAvailabilityRequestDTO requestDTO);

    void blockCarDatesForRental(Long carId, LocalDate startDate, LocalDate endDate);

    void unblockCarDates(Long carId, Long userId, LocalDate startDate, LocalDate endDate);

    void unblockCarDatesInternal(Long carId, LocalDate startDate, LocalDate endDate);
}
