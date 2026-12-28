package com.driftify.car.listing.service.impl;

import com.driftify.car.listing.exception.CarNotFoundException;
import com.driftify.exception.UnauthorizedOperationException;
import com.driftify.car.listing.model.Car;
import com.driftify.user.model.User;
import com.driftify.car.listing.repository.CarRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CarValidationServiceImplTest {

    private static final Long OWNER_ID = 1L;
    private static final Long DIFFERENT_USER_ID = 2L;
    private static final Long CAR_ID = 10L;

    @Mock
    private CarRepository carRepository;

    private CarValidationServiceImpl carValidationService;

    @BeforeEach
    void setUp() {
        carValidationService = new CarValidationServiceImpl(carRepository);
    }

    @Test
    void shouldReturnActiveCar() {
        Car expectedCar = createCar();

        when(carRepository.findByIdAndDeletedAtIsNull(CAR_ID))
                .thenReturn(Optional.of(expectedCar));

        Car actualCar = carValidationService.getCarOrThrow(CAR_ID);

        assertSame(expectedCar, actualCar);

        verify(carRepository).findByIdAndDeletedAtIsNull(CAR_ID);
    }

    @Test
    void shouldRejectMissingOrDeletedCar() {
        when(carRepository.findByIdAndDeletedAtIsNull(CAR_ID))
                .thenReturn(Optional.empty());

        CarNotFoundException exception = assertThrows(
                CarNotFoundException.class,
                () -> carValidationService.getCarOrThrow(CAR_ID)
        );

        assertEquals(
                "Car with ID: 10 does not exist",
                exception.getMessage()
        );
    }

    @Test
    void shouldReturnActiveCarWhenUserIsOwner() {
        Car expectedCar = createCar();

        when(carRepository.findByIdAndDeletedAtIsNull(CAR_ID))
                .thenReturn(Optional.of(expectedCar));

        Car actualCar = carValidationService.getActiveCarAndVerifyOwner(CAR_ID, OWNER_ID);

        assertSame(expectedCar, actualCar);

        verify(carRepository).findByIdAndDeletedAtIsNull(CAR_ID);
        verify(carRepository, never()).findActiveCarByIdForUpdate(anyLong());
    }

    @Test
    void shouldRejectActiveCarWhenUserIsNotOwner() {
        Car car = createCar();

        when(carRepository.findByIdAndDeletedAtIsNull(CAR_ID))
                .thenReturn(Optional.of(car));

        UnauthorizedOperationException exception = assertThrows(
                UnauthorizedOperationException.class,
                () -> carValidationService.getActiveCarAndVerifyOwner(CAR_ID, DIFFERENT_USER_ID)
        );

        assertEquals(
                "You do not own this car",
                exception.getMessage()
        );

        verify(carRepository).findByIdAndDeletedAtIsNull(CAR_ID);
        verify(carRepository, never()).findActiveCarByIdForUpdate(anyLong());
    }

    @Test
    void shouldReturnLockedActiveCarForUpdate() {
        Car expectedCar = createCar();

        when(carRepository.findActiveCarByIdForUpdate(CAR_ID))
                .thenReturn(Optional.of(expectedCar));

        Car actualCar = carValidationService.getActiveCarForUpdateOrThrow(CAR_ID);

        assertSame(expectedCar, actualCar);

        verify(carRepository).findActiveCarByIdForUpdate(CAR_ID);
    }

    @Test
    void shouldRejectMissingOrDeletedCarForUpdate() {
        when(carRepository.findActiveCarByIdForUpdate(CAR_ID))
                .thenReturn(Optional.empty());

        CarNotFoundException exception = assertThrows(
                CarNotFoundException.class,
                () -> carValidationService.getActiveCarForUpdateOrThrow(CAR_ID)
        );

        assertEquals(
                "Car with ID: " + CAR_ID + " does not exist",
                exception.getMessage()
        );
    }

    @Test
    void shouldReturnLockedCarForUpdateRegardlessOfDeletionState() {
        Car expectedCar = createCar();

        when(carRepository.findByIdForUpdate(CAR_ID))
                .thenReturn(Optional.of(expectedCar));

        Car actualCar = carValidationService.getCarForUpdateOrThrow(CAR_ID);

        assertSame(expectedCar, actualCar);

        verify(carRepository).findByIdForUpdate(CAR_ID);
    }

    @Test
    void shouldRejectMissingCarForUpdate() {
        when(carRepository.findByIdForUpdate(CAR_ID))
                .thenReturn(Optional.empty());

        CarNotFoundException exception = assertThrows(
                CarNotFoundException.class,
                () -> carValidationService.getCarForUpdateOrThrow(CAR_ID)
        );

        assertEquals(
                "Car with ID: " + CAR_ID + " does not exist",
                exception.getMessage()
        );
    }

    @Test
    void shouldReturnLockedCarWhenUserIsOwner() {
        Car expectedCar = createCar();

        when(carRepository.findActiveCarByIdForUpdate(CAR_ID))
                .thenReturn(Optional.of(expectedCar));

        Car actualCar = carValidationService.getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID);

        assertSame(expectedCar, actualCar);

        verify(carRepository).findActiveCarByIdForUpdate(CAR_ID);
    }

    @Test
    void shouldRejectUpdateWhenUserIsNotOwner() {
        Car car = createCar();

        when(carRepository.findActiveCarByIdForUpdate(CAR_ID))
                .thenReturn(Optional.of(car));

        UnauthorizedOperationException exception = assertThrows(
                UnauthorizedOperationException.class,
                () -> carValidationService.getActiveCarForUpdateAndVerifyOwner(CAR_ID, DIFFERENT_USER_ID)
        );

        assertEquals(
                "You do not own this car",
                exception.getMessage()
        );
    }

    private Car createCar() {
        User owner = User.builder()
                .id(OWNER_ID)
                .build();

        return Car.builder()
                .id(CAR_ID)
                .owner(owner)
                .build();
    }
}
