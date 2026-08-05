package com.driftify.mapper;

import com.driftify.model.Car;
import com.driftify.model.dto.CarResponseDTO;
import com.driftify.repository.CarImageRepository;
import com.driftify.repository.projection.CarPrimaryImageProjection;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class CarResponseMapper {

    private final ModelMapper modelMapper;
    private final CarImageRepository carImageRepository;

    public CarResponseDTO toResponse(Car car) {
        Long primaryImageId = carImageRepository
                .findPrimaryImageIdByCarId(car.getId())
                .orElse(null);

        return mapToResponseDTO(car, primaryImageId);
    }

    public Page<CarResponseDTO> toResponse(Page<Car> cars) {
        Set<Long> carIds = cars.getContent()
                .stream()
                .map(Car::getId)
                .collect(Collectors.toSet());

        Map<Long, Long> primaryImageIds = loadPrimaryImageIds(carIds);

        return cars.map(car -> mapToResponseDTO(car, primaryImageIds.get(car.getId())));
    }

    private CarResponseDTO mapToResponseDTO(Car car, Long primaryImageId) {
        CarResponseDTO responseDTO = modelMapper.map(car, CarResponseDTO.class);

        responseDTO.setPrimaryImageId(primaryImageId);

        return responseDTO;
    }

    private Map<Long, Long> loadPrimaryImageIds(Collection<Long> carIds) {
        if (carIds.isEmpty()) {
            return Map.of();
        }

        return carImageRepository
                .findPrimaryImageIdsByCarIds(carIds)
                .stream()
                .collect(Collectors.toMap(
                        CarPrimaryImageProjection::getCarId,
                        CarPrimaryImageProjection::getImageId
                ));
    }
}