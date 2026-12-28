package com.driftify.car.listing.service.impl;

import com.driftify.exception.InvalidOperationException;
import com.driftify.car.listing.mapper.CarResponseMapper;
import com.driftify.car.listing.model.Car;
import com.driftify.user.model.User;
import com.driftify.car.listing.dto.AddressDTO;
import com.driftify.car.listing.dto.CarRequestDTO;
import com.driftify.car.listing.dto.CarResponseDTO;
import com.driftify.car.listing.dto.CarUpdateDTO;
import com.driftify.car.listing.model.embedded.Address;
import com.driftify.car.listing.model.enumeration.FuelType;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.car.listing.model.enumeration.Transmission;
import com.driftify.car.listing.repository.CarRepository;
import com.driftify.rental.repository.RentalRepository;
import com.driftify.car.listing.service.CarValidationService;
import com.driftify.user.service.UserValidationService;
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

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CarServiceImplTest {

    private static final Long OWNER_ID = 1L;
    private static final Long CAR_ID = 10L;

    private static final BigDecimal DAILY_RATE = new BigDecimal("100.00");

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-09-29T10:15:30Z"),
            ZoneId.of("Europe/Skopje")
    );

    private static final LocalDateTime DELETION_TIME = LocalDateTime.of(
            2026,
            9,
            29,
            12,
            15,
            30
    );

    @Mock
    private CarRepository carRepository;

    @Mock
    private RentalRepository rentalRepository;

    @Mock
    private UserValidationService userValidationService;

    @Mock
    private CarValidationService carValidationService;

    @Mock
    private ModelMapper modelMapper;

    @Mock
    private CarResponseMapper carResponseMapper;

    private CarServiceImpl carService;

    @BeforeEach
    void setUp() {
        carService = new CarServiceImpl(
                carRepository,
                rentalRepository,
                userValidationService,
                carValidationService,
                modelMapper,
                carResponseMapper,
                FIXED_CLOCK
        );
    }

    @Test
    void shouldCreateCarForOwnerUsingNormalizedTextFields() {
        User owner = createOwner();
        CarRequestDTO request = createCarRequest();

        Address mappedAddress = createAddress();
        CarResponseDTO expectedResponse = CarResponseDTO.builder()
                .id(CAR_ID)
                .build();

        when(userValidationService.getUserOrThrow(OWNER_ID))
                .thenReturn(owner);

        when(modelMapper.map(request.getLocation(), Address.class))
                .thenReturn(mappedAddress);

        when(carRepository.saveAndFlush(any(Car.class)))
                .thenAnswer(invocation -> {
                    Car car = invocation.getArgument(0);
                    car.setId(CAR_ID);

                    return car;
                });

        when(carResponseMapper.toResponse(any(Car.class)))
                .thenReturn(expectedResponse);

        CarResponseDTO actualResponse = carService.createCar(OWNER_ID, request);

        ArgumentCaptor<Car> carCaptor = ArgumentCaptor.forClass(Car.class);

        verify(carRepository).saveAndFlush(carCaptor.capture());

        Car savedCar = carCaptor.getValue();

        assertAll(
                () -> assertSame(expectedResponse, actualResponse),
                () -> assertEquals(CAR_ID, savedCar.getId()),
                () -> assertSame(owner, savedCar.getOwner()),
                () -> assertEquals("BMW", savedCar.getBrand()),
                () -> assertEquals("M3", savedCar.getModel()),
                () -> assertEquals("Sedan", savedCar.getCategory()),
                () -> assertEquals(50000, savedCar.getMileage()),
                () -> assertEquals(5, savedCar.getSeatingCapacity()),
                () -> assertEquals(
                        LocalDate.of(2022, 5, 10),
                        savedCar.getFirstRegistration()
                ),
                () -> assertEquals(4, savedCar.getNumberOfDoors()),
                () -> assertEquals(FuelType.PETROL, savedCar.getFuelType()),
                () -> assertEquals(Transmission.AUTOMATIC, savedCar.getTransmission()),
                () -> assertEquals(8.5, savedCar.getFuelConsumption()),
                () -> assertEquals(DAILY_RATE, savedCar.getDailyRate()),
                () -> assertEquals("Performance sedan", savedCar.getDescription()),
                () -> assertEquals(
                        Map.of(
                                "gps",
                                true,
                                "airConditioning",
                                true
                        ),
                        savedCar.getAdditionalFeatures()
                ),
                () -> assertSame(mappedAddress, savedCar.getLocation())
        );

        verify(carResponseMapper).toResponse(savedCar);
    }

    @Test
    void shouldSoftDeleteCarAndClosePendingRentalRequests() {
        Car car = createCar();

        when(carValidationService.getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(car);

        carService.deleteCar(OWNER_ID, CAR_ID);

        assertEquals(DELETION_TIME, car.getDeletedAt());

        verify(rentalRepository).markPendingRentalsAsUnavailableForDeactivatedCar(
                CAR_ID,
                DELETION_TIME
        );

        verify(carRepository, never()).delete(any(Car.class));
    }

    @Test
    void shouldReturnPageOfActiveCars() {
        Pageable pageable = PageRequest.of(0, 10);

        Page<Car> cars = new PageImpl<>(
                List.of(createCar()),
                pageable,
                1
        );

        Page<CarResponseDTO> expectedResponse = new PageImpl<>(
                List.of(CarResponseDTO.builder()
                        .id(CAR_ID)
                        .build()
                ),
                pageable,
                1
        );

        when(carRepository.findByDeletedAtIsNull(pageable))
                .thenReturn(cars);

        when(carResponseMapper.toResponse(cars))
                .thenReturn(expectedResponse);

        Page<CarResponseDTO> actualResponse = carService.getAllCars(pageable);

        assertSame(expectedResponse, actualResponse);

        verify(carRepository).findByDeletedAtIsNull(pageable);
        verify(carResponseMapper).toResponse(cars);
    }

    @Test
    void shouldReturnActiveCarById() {
        Car car = createCar();

        CarResponseDTO expectedResponse = CarResponseDTO.builder()
                .id(CAR_ID)
                .build();

        when(carValidationService.getCarOrThrow(CAR_ID))
                .thenReturn(car);

        when(carResponseMapper.toResponse(car))
                .thenReturn(expectedResponse);

        CarResponseDTO actualResponse = carService.getCarById(CAR_ID);

        assertSame(expectedResponse, actualResponse);

        verify(carValidationService).getCarOrThrow(CAR_ID);
        verify(carResponseMapper).toResponse(car);
    }

    @Test
    void shouldUpdateEveryProvidedCarField() {
        Car car = createCar();

        AddressDTO updatedLocation = AddressDTO.builder()
                .country("Germany")
                .city("Berlin")
                .street("Updated Street")
                .number("20")
                .postalCode("10115")
                .build();

        Address mappedAddress = Address.builder()
                .country("Germany")
                .city("Berlin")
                .street("Updated Street")
                .number("20")
                .postalCode("10115")
                .build();

        Map<String, Boolean> updatedFeatures = Map.of(
                "gps",
                false,
                "heatedSeats",
                true
        );

        CarUpdateDTO updateDTO = CarUpdateDTO.builder()
                .brand("  Audi  ")
                .model("  RS6  ")
                .category("  Wagon  ")
                .mileage(60000)
                .seatingCapacity(5)
                .numberOfDoors(5)
                .fuelType(FuelType.HYBRID)
                .transmission(Transmission.DUAL_CLUTCH)
                .fuelConsumption(7.2)
                .dailyRate(new BigDecimal("150.00"))
                .description("Updated description")
                .additionalFeatures(updatedFeatures)
                .location(updatedLocation)
                .build();

        CarResponseDTO expectedResponse = CarResponseDTO.builder()
                .id(CAR_ID)
                .build();

        when(carValidationService.getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(car);

        when(modelMapper.map(updatedLocation, Address.class))
                .thenReturn(mappedAddress);

        when(carRepository.save(car))
                .thenReturn(car);

        when(carResponseMapper.toResponse(car))
                .thenReturn(expectedResponse);

        CarResponseDTO actualResponse = carService.updateCar(
                CAR_ID,
                OWNER_ID,
                updateDTO
        );

        assertAll(
                () -> assertSame(expectedResponse, actualResponse),
                () -> assertEquals("Audi", car.getBrand()),
                () -> assertEquals("RS6", car.getModel()),
                () -> assertEquals("Wagon", car.getCategory()),
                () -> assertEquals(60000, car.getMileage()),
                () -> assertEquals(5, car.getSeatingCapacity()),
                () -> assertEquals(5, car.getNumberOfDoors()),
                () -> assertEquals(FuelType.HYBRID, car.getFuelType()),
                () -> assertEquals(Transmission.DUAL_CLUTCH, car.getTransmission()),
                () -> assertEquals(7.2, car.getFuelConsumption()),
                () -> assertEquals(
                        new BigDecimal("150.00"),
                        car.getDailyRate()
                ),
                () -> assertEquals("Updated description", car.getDescription()),
                () -> assertSame(updatedFeatures, car.getAdditionalFeatures()),
                () -> assertSame(mappedAddress, car.getLocation())
        );

        verify(carRepository).save(car);
        verify(carResponseMapper).toResponse(car);
    }

    @Test
    void shouldUpdateOnlyProvidedFieldAndPreserveRemainingFields() {
        Car car = createCar();

        CarUpdateDTO updateDTO = CarUpdateDTO.builder()
                .brand("  Mercedes-Benz  ")
                .build();

        CarResponseDTO expectedResponse = CarResponseDTO.builder()
                .id(CAR_ID)
                .build();

        when(carValidationService.getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(car);

        when(carRepository.save(car))
                .thenReturn(car);

        when(carResponseMapper.toResponse(car))
                .thenReturn(expectedResponse);

        CarResponseDTO actualResponse = carService.updateCar(
                CAR_ID,
                OWNER_ID,
                updateDTO
        );

        assertAll(
                () -> assertSame(expectedResponse, actualResponse),
                () -> assertEquals("Mercedes-Benz", car.getBrand()),
                () -> assertEquals("M3", car.getModel()),
                () -> assertEquals("Sedan", car.getCategory()),
                () -> assertEquals(50000, car.getMileage()),
                () -> assertEquals(DAILY_RATE, car.getDailyRate()),
                () -> assertEquals(FuelType.PETROL, car.getFuelType()),
                () -> assertEquals(Transmission.AUTOMATIC, car.getTransmission()),
                () -> assertEquals("Munich", car.getLocation().getCity())
        );

        verifyNoInteractions(modelMapper);
    }

    @Test
    void shouldRejectUpdateWithoutProvidedFields() {
        CarUpdateDTO updateDTO = CarUpdateDTO.builder()
                .build();

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> carService.updateCar(CAR_ID, OWNER_ID, updateDTO)
        );

        assertEquals(
                "At least one car field must be provided",
                exception.getMessage()
        );

        verifyNoInteractions(
                carRepository,
                rentalRepository,
                userValidationService,
                carValidationService,
                modelMapper,
                carResponseMapper
        );
    }

    private User createOwner() {
        return User.builder()
                .id(OWNER_ID)
                .build();
    }

    private CarRequestDTO createCarRequest() {
        return CarRequestDTO.builder()
                .brand("  BMW  ")
                .model("  M3  ")
                .category("  Sedan  ")
                .mileage(50000)
                .seatingCapacity(5)
                .firstRegistration(LocalDate.of(2022, 5, 10))
                .numberOfDoors(4)
                .fuelType(FuelType.PETROL)
                .transmission(Transmission.AUTOMATIC)
                .fuelConsumption(8.5)
                .dailyRate(DAILY_RATE)
                .description("Performance sedan")
                .additionalFeatures(Map.of(
                        "gps",
                        true,
                        "airConditioning",
                        true
                ))
                .location(AddressDTO.builder()
                        .country("Germany")
                        .city("Munich")
                        .street("Main Street")
                        .number("10")
                        .postalCode("80331")
                        .build())
                .build();
    }

    private Car createCar() {
        return Car.builder()
                .id(CAR_ID)
                .owner(createOwner())
                .brand("BMW")
                .model("M3")
                .category("Sedan")
                .mileage(50000)
                .seatingCapacity(5)
                .firstRegistration(LocalDate.of(2022, 5, 10))
                .numberOfDoors(4)
                .fuelType(FuelType.PETROL)
                .transmission(Transmission.AUTOMATIC)
                .fuelConsumption(8.5)
                .dailyRate(DAILY_RATE)
                .description("Performance sedan")
                .additionalFeatures(Map.of(
                        "gps",
                        true,
                        "airConditioning",
                        true
                ))
                .location(createAddress())
                .build();
    }

    private Address createAddress() {
        return Address.builder()
                .country("Germany")
                .city("Munich")
                .street("Main Street")
                .number("10")
                .postalCode("80331")
                .build();
    }
}
