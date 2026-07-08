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

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CarSearchServiceImpl implements CarSearchService {

    private final CarSearchRepository carSearchRepository;
    private final ModelMapper modelMapper;

    @Override
    public Page<CarResponseDTO> searchCars(CarSearchRequestDTO searchRequest, Pageable pageable) {
        return carSearchRepository.searchCars(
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
                        pageable)
                .map(car -> modelMapper.map(car, CarResponseDTO.class));
    }

    private String enumName(Enum<?> value) {
        return Optional.ofNullable(value)
                .map(Enum::name)
                .orElse(null);
    }
}