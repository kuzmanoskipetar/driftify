package com.driftify.car.listing.mapper;

import com.driftify.car.listing.model.Car;
import com.driftify.car.listing.dto.CarResponseDTO;
import com.driftify.car.image.repository.CarImageRepository;
import com.driftify.car.image.repository.projection.CarPrimaryImageProjection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CarResponseMapperTest {

    private static final Long FIRST_CAR_ID = 10L;
    private static final Long SECOND_CAR_ID = 20L;
    private static final Long FIRST_IMAGE_ID = 100L;
    private static final String FIRST_IMAGE_URL = "https://res.cloudinary.com/test/image/upload/first-image.jpg";

    @Mock
    private ModelMapper modelMapper;

    @Mock
    private CarImageRepository carImageRepository;

    private CarResponseMapper carResponseMapper;

    @BeforeEach
    void setUp() {
        carResponseMapper = new CarResponseMapper(
                modelMapper,
                carImageRepository
        );
    }

    @Test
    void shouldMapSingleCarWithPrimaryImageMetadata() {
        Car car = createCar(FIRST_CAR_ID);

        CarResponseDTO mappedResponse = CarResponseDTO.builder()
                .id(FIRST_CAR_ID)
                .build();

        CarPrimaryImageProjection primaryImage = mock(CarPrimaryImageProjection.class);

        when(primaryImage.getImageId())
                .thenReturn(FIRST_IMAGE_ID);

        when(primaryImage.getImageUrl())
                .thenReturn(FIRST_IMAGE_URL);

        when(carImageRepository.findPrimaryImageByCarId(FIRST_CAR_ID))
                .thenReturn(Optional.of(primaryImage));

        when(modelMapper.map(car, CarResponseDTO.class))
                .thenReturn(mappedResponse);

        CarResponseDTO response = carResponseMapper.toResponse(car);

        assertAll(
                () -> assertSame(mappedResponse, response),
                () -> assertEquals(
                        FIRST_IMAGE_ID,
                        response.getPrimaryImageId()
                ),
                () -> assertEquals(
                        FIRST_IMAGE_URL,
                        response.getPrimaryImageUrl()
                )
        );

        verify(carImageRepository).findPrimaryImageByCarId(FIRST_CAR_ID);
        verify(modelMapper).map(car, CarResponseDTO.class);
    }

    @Test
    void shouldMapSingleCarWithoutPrimaryImage() {
        Car car = createCar(FIRST_CAR_ID);

        CarResponseDTO mappedResponse = CarResponseDTO.builder()
                .id(FIRST_CAR_ID)
                .primaryImageId(999L)
                .primaryImageUrl("stale-url")
                .build();

        when(carImageRepository.findPrimaryImageByCarId(FIRST_CAR_ID))
                .thenReturn(Optional.empty());

        when(modelMapper.map(car, CarResponseDTO.class))
                .thenReturn(mappedResponse);

        CarResponseDTO response = carResponseMapper.toResponse(car);

        assertAll(
                () -> assertSame(mappedResponse, response),
                () -> assertNull(response.getPrimaryImageId()),
                () -> assertNull(response.getPrimaryImageUrl())
        );

        verify(carImageRepository).findPrimaryImageByCarId(FIRST_CAR_ID);
    }

    @Test
    void shouldMapPageUsingSingleBulkPrimaryImageLookup() {
        Car firstCar = createCar(FIRST_CAR_ID);
        Car secondCar = createCar(SECOND_CAR_ID);

        Pageable pageable = PageRequest.of(1, 2);

        Page<Car> cars = new PageImpl<>(
                List.of(
                        firstCar,
                        secondCar
                ),
                pageable,
                5
        );

        CarResponseDTO firstResponse = CarResponseDTO.builder()
                .id(FIRST_CAR_ID)
                .build();

        CarResponseDTO secondResponse = CarResponseDTO.builder()
                .id(SECOND_CAR_ID)
                .primaryImageId(999L)
                .build();

        CarPrimaryImageProjection firstImageProjection = createPrimaryImageProjection(
                FIRST_CAR_ID,
                FIRST_IMAGE_ID,
                FIRST_IMAGE_URL
        );

        when(carImageRepository.findPrimaryImagesByCarIds(anyCollection()))
                .thenReturn(List.of(firstImageProjection));

        when(modelMapper.map(firstCar, CarResponseDTO.class))
                .thenReturn(firstResponse);

        when(modelMapper.map(secondCar, CarResponseDTO.class))
                .thenReturn(secondResponse);

        Page<CarResponseDTO> response = carResponseMapper.toResponse(cars);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<Long>> carIdsCaptor = ArgumentCaptor.forClass(Collection.class);

        verify(carImageRepository).findPrimaryImagesByCarIds(carIdsCaptor.capture());

        Collection<Long> requestedCarIds = carIdsCaptor.getValue();

        assertAll(
                () -> assertEquals(
                        Set.of(
                                FIRST_CAR_ID,
                                SECOND_CAR_ID
                        ),
                        Set.copyOf(requestedCarIds)
                ),
                () -> assertEquals(2, response.getContent().size()),
                () -> assertSame(firstResponse, response.getContent().get(0)),
                () -> assertSame(secondResponse, response.getContent().get(1)),
                () -> assertEquals(
                        FIRST_IMAGE_ID,
                        response.getContent().get(0).getPrimaryImageId()
                ),
                () -> assertEquals(
                        FIRST_IMAGE_URL,
                        response.getContent().get(0).getPrimaryImageUrl()
                ),
                () -> assertNull(
                        response.getContent().get(1).getPrimaryImageId()
                ),
                () -> assertNull(
                        response.getContent().get(1).getPrimaryImageUrl()
                ),
                () -> assertEquals(1, response.getNumber()),
                () -> assertEquals(2, response.getSize()),
                () -> assertEquals(5, response.getTotalElements())
        );

        verify(carImageRepository, never()).findPrimaryImageByCarId(anyLong());
        verify(carImageRepository, times(1)).findPrimaryImagesByCarIds(anyCollection());

        verify(modelMapper).map(firstCar, CarResponseDTO.class);
        verify(modelMapper).map(secondCar, CarResponseDTO.class);
    }

    @Test
    void shouldMapEmptyPageWithoutQueryingPrimaryImages() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Car> cars = Page.empty(pageable);

        Page<CarResponseDTO> response = carResponseMapper.toResponse(cars);

        assertAll(
                () -> assertTrue(response.isEmpty()),
                () -> assertEquals(0, response.getNumber()),
                () -> assertEquals(10, response.getSize()),
                () -> assertEquals(0, response.getTotalElements())
        );

        verifyNoInteractions(
                modelMapper,
                carImageRepository
        );
    }

    private Car createCar(Long carId) {
        return Car.builder()
                .id(carId)
                .build();
    }

    private CarPrimaryImageProjection createPrimaryImageProjection(
            Long carId,
            Long imageId,
            String imageUrl
    ) {
        CarPrimaryImageProjection projection = mock(CarPrimaryImageProjection.class);

        when(projection.getCarId())
                .thenReturn(carId);

        when(projection.getImageId())
                .thenReturn(imageId);

        when(projection.getImageUrl())
                .thenReturn(imageUrl);

        return projection;
    }
}
