package com.driftify.car.listing.mapper;

import com.driftify.car.listing.model.Car;
import com.driftify.car.listing.dto.CarResponseDTO;
import com.driftify.car.image.repository.CarImageRepository;
import com.driftify.car.image.repository.projection.CarPrimaryImageProjection;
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
        CarPrimaryImageProjection primaryImage = carImageRepository
                .findPrimaryImageByCarId(car.getId())
                .orElse(null);

        return mapToResponseDTO(car, primaryImage);
    }

    public Page<CarResponseDTO> toResponse(Page<Car> cars) {
        Set<Long> carIds = cars.getContent()
                .stream()
                .map(Car::getId)
                .collect(Collectors.toSet());

        Map<Long, CarPrimaryImageProjection> primaryImages = loadPrimaryImages(carIds);

        return cars.map(car -> mapToResponseDTO(car, primaryImages.get(car.getId())));
    }

    private CarResponseDTO mapToResponseDTO(Car car, CarPrimaryImageProjection primaryImage) {
        CarResponseDTO responseDTO = modelMapper.map(car, CarResponseDTO.class);

        if (primaryImage == null) {
            responseDTO.setPrimaryImageId(null);
            responseDTO.setPrimaryImageUrl(null);

            return responseDTO;
        }

        responseDTO.setPrimaryImageId(primaryImage.getImageId());
        responseDTO.setPrimaryImageUrl(primaryImage.getImageUrl());

        return responseDTO;
    }

    private Map<Long, CarPrimaryImageProjection> loadPrimaryImages(Collection<Long> carIds) {
        if (carIds.isEmpty()) {
            return Map.of();
        }

        return carImageRepository
                .findPrimaryImagesByCarIds(carIds)
                .stream()
                .collect(Collectors.toMap(
                        CarPrimaryImageProjection::getCarId,
                        primaryImage -> primaryImage
                ));
    }
}
