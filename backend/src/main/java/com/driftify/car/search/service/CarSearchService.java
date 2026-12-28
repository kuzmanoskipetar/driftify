package com.driftify.car.search.service;

import com.driftify.car.listing.dto.CarResponseDTO;
import com.driftify.car.search.dto.CarSearchRequestDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface CarSearchService {
    Page<CarResponseDTO> searchCars(CarSearchRequestDTO searchRequest, Pageable pageable);
}
