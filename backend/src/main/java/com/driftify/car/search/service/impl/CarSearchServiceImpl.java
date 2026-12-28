package com.driftify.car.search.service.impl;

import com.driftify.car.listing.mapper.CarResponseMapper;
import com.driftify.car.listing.model.Car;
import com.driftify.car.listing.dto.CarResponseDTO;
import com.driftify.car.search.dto.CarSearchRequestDTO;
import com.driftify.car.search.repository.CarSearchRepository;
import com.driftify.car.search.service.CarSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CarSearchServiceImpl implements CarSearchService {

    private final CarSearchRepository carSearchRepository;
    private final CarResponseMapper carResponseMapper;

    @Override
    public Page<CarResponseDTO> searchCars(CarSearchRequestDTO searchRequest, Pageable pageable) {
        Page<Car> cars = carSearchRepository.searchCars(
                searchRequest.getLocation(),
                searchRequest.getStartDate(),
                searchRequest.getEndDate(),
                searchRequest.getBrand(),
                searchRequest.getModel(),
                searchRequest.getCategory(),
                enumName(searchRequest.getFuelType()),
                enumName(searchRequest.getTransmission()),
                searchRequest.getMinSeatingCapacity(),
                searchRequest.getMinPrice(),
                searchRequest.getMaxPrice(),
                pageable
        );

        return carResponseMapper.toResponse(cars);
    }

    private String enumName(Enum<?> value) {
        return Optional.ofNullable(value)
                .map(Enum::name)
                .orElse(null);
    }
}
