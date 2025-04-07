package com.driftify.service.imple;

import com.driftify.model.Car;
import com.driftify.model.dto.CarResponseDTO;
import com.driftify.model.dto.CarSearchRequestDTO;
import com.driftify.repository.CarSearchRepository;
import com.driftify.service.CarSearchService;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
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
    public Page<CarResponseDTO> searchCars(CarSearchRequestDTO searchRequest) {
        Pageable pageable = PageRequest.of(searchRequest.getPage(), searchRequest.getSize());

        Page<Car> carPage = carRepository.searchByLocationAndDates(
                searchRequest.getLocation(),
                searchRequest.getStartDate(),
                searchRequest.getEndDate(),
                pageable);

        return carPage.map(car -> modelMapper.map(car, CarResponseDTO.class));
    }
}