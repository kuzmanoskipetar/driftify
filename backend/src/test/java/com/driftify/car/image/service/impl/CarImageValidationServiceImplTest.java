package com.driftify.car.image.service.impl;

import com.driftify.car.image.exception.ImageNotFoundException;
import com.driftify.car.listing.model.Car;
import com.driftify.car.image.model.CarImage;
import com.driftify.car.image.repository.CarImageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CarImageValidationServiceImplTest {

    private static final Long CAR_ID = 10L;
    private static final Long IMAGE_ID = 100L;
    private static final Long DIFFERENT_CAR_ID = 20L;

    @Mock
    private CarImageRepository carImageRepository;

    private CarImageValidationServiceImpl carImageValidationService;

    @BeforeEach
    void setUp() {
        carImageValidationService = new CarImageValidationServiceImpl(carImageRepository);
    }

    @Test
    void shouldReturnImageWhenItBelongsToRequestedCar() {
        CarImage expectedImage = createCarImage(CAR_ID);

        when(carImageRepository.findById(IMAGE_ID))
                .thenReturn(Optional.of(expectedImage));

        CarImage actualImage = carImageValidationService.getImageAndVerifyBelongsToCar(CAR_ID, IMAGE_ID);

        assertSame(expectedImage, actualImage);

        verify(carImageRepository).findById(IMAGE_ID);
    }

    @Test
    void shouldRejectMissingImage() {
        when(carImageRepository.findById(IMAGE_ID))
                .thenReturn(Optional.empty());

        ImageNotFoundException exception = assertThrows(
                ImageNotFoundException.class,
                () -> carImageValidationService.getImageAndVerifyBelongsToCar(CAR_ID, IMAGE_ID)
        );

        assertEquals(
                "Image not found",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectImageBelongingToDifferentCar() {
        CarImage image = createCarImage(DIFFERENT_CAR_ID);

        when(carImageRepository.findById(IMAGE_ID))
                .thenReturn(Optional.of(image));

        ImageNotFoundException exception = assertThrows(
                ImageNotFoundException.class,
                () -> carImageValidationService.getImageAndVerifyBelongsToCar(CAR_ID, IMAGE_ID)
        );

        assertEquals(
                "Image does not belong to the specified car",
                exception.getMessage()
        );
    }

    private CarImage createCarImage(Long carId) {
        return CarImage.builder()
                .id(IMAGE_ID)
                .car(Car.builder()
                        .id(carId)
                        .build())
                .build();
    }
}
