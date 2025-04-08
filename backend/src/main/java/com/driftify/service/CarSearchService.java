package com.driftify.service;

import com.driftify.model.dto.CarResponseDTO;
import com.driftify.model.dto.CarSearchRequestDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface CarSearchService {
    Page<CarResponseDTO> searchCars(CarSearchRequestDTO searchRequest, Pageable pageable);
}
