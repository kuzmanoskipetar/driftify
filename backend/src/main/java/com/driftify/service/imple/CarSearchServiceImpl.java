package com.driftify.service.imple;

import com.driftify.model.dto.CarResponseDTO;
import com.driftify.model.dto.CarSearchRequestDTO;
import com.driftify.repository.CarSearchRepository;
import com.driftify.service.CarSearchService;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class CarSearchServiceImpl implements CarSearchService {

    private final CarSearchRepository carRepository;
    private final ModelMapper modelMapper;

    @Override
    public Page<CarResponseDTO> searchCars(
            CarSearchRequestDTO searchRequest,
            Pageable pageable
    ) {
        if (!searchRequest.hasFilterParameters()) {
            return carRepository.basicSearch(searchRequest.getLocation(), searchRequest.getStartDate(), searchRequest.getEndDate(), pageable)
                    .map(car -> modelMapper.map(car, CarResponseDTO.class));
        } else {
            return carRepository.advancedFilteredSearch(
                            searchRequest.getLocation(),
                            searchRequest.getStartDate(),
                            searchRequest.getEndDate(),
                            searchRequest.getBrand(),
                            searchRequest.getModel(),
                            searchRequest.getCategory(),
                            searchRequest.getFuelType(),
                            searchRequest.getTransmission(),
                            searchRequest.getMinSeatingCapacity(),
                            searchRequest.getMinPrice(),
                            searchRequest.getMaxPrice(), pageable)
                    .map(car -> modelMapper.map(car, CarResponseDTO.class));
        }
    }
}