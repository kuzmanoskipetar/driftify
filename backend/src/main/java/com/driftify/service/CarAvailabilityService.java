package com.driftify.service;

import com.driftify.model.dto.CarAvailabilityRequestDTO;
import com.driftify.model.dto.CarAvailabilityResponseDTO;
import jakarta.validation.Valid;

import java.util.List;

public interface CarAvailabilityService {
    List<CarAvailabilityResponseDTO> blockCarDates(Long carId, Long userId, CarAvailabilityRequestDTO requestDTO);
}
