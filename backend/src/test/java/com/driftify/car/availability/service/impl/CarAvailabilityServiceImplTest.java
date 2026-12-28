package com.driftify.car.availability.service.impl;

import com.driftify.car.availability.exception.DateUnavailableException;
import com.driftify.exception.InvalidOperationException;
import com.driftify.car.listing.model.Car;
import com.driftify.car.availability.model.CarAvailability;
import com.driftify.car.availability.dto.AvailabilityConflictRentalResponseDTO;
import com.driftify.car.availability.dto.CarAvailabilityBlockResponseDTO;
import com.driftify.car.availability.dto.CarAvailabilityConflictPreviewResponseDTO;
import com.driftify.car.availability.dto.CarAvailabilityRequestDTO;
import com.driftify.car.availability.dto.CarAvailabilityResponseDTO;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.car.availability.model.enumeration.UnavailabilityReason;
import com.driftify.car.availability.repository.CarAvailabilityRepository;
import com.driftify.rental.repository.RentalRepository;
import com.driftify.car.availability.service.CarAvailabilityValidationService;
import com.driftify.car.listing.service.CarValidationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.*;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CarAvailabilityServiceImplTest {

    private static final Long OWNER_ID = 1L;
    private static final Long CAR_ID = 10L;

    private static final LocalDate START_DATE = LocalDate.of(2099, 6, 1);

    private static final LocalDate END_DATE = LocalDate.of(2099, 6, 3);

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-09-29T10:15:30Z"),
            ZoneId.of("Europe/Skopje")
    );

    private static final LocalDateTime BLOCKED_AT = LocalDateTime.of(
            2026,
            9,
            29,
            12,
            15,
            30
    );

    @Mock
    private CarAvailabilityRepository carAvailabilityRepository;

    @Mock
    private RentalRepository rentalRepository;

    @Mock
    private CarValidationService carValidationService;

    @Mock
    private CarAvailabilityValidationService validationService;

    @Mock
    private ModelMapper modelMapper;

    private CarAvailabilityServiceImpl availabilityService;

    @BeforeEach
    void setUp() {
        availabilityService = new CarAvailabilityServiceImpl(
                carAvailabilityRepository,
                rentalRepository,
                carValidationService,
                validationService,
                modelMapper,
                FIXED_CLOCK
        );
    }

    @Test
    void shouldPreviewPendingRequestsAffectedByDateBlock() {
        CarAvailabilityRequestDTO request = availabilityRequest(UnavailabilityReason.MAINTENANCE);

        when(carValidationService.getActiveCarAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(createCar());

        when(validationService.isCarAvailable(CAR_ID, START_DATE, END_DATE))
                .thenReturn(true);

        when(rentalRepository.countPendingRentalsOverlappingPeriod(
                CAR_ID,
                START_DATE,
                END_DATE
        ))
                .thenReturn(2L);

        CarAvailabilityConflictPreviewResponseDTO response =
                availabilityService.previewBlockConflicts(
                        CAR_ID,
                        OWNER_ID,
                        request
                );

        assertAll(
                () -> assertEquals(CAR_ID, response.getCarId()),
                () -> assertEquals(START_DATE, response.getStartDate()),
                () -> assertEquals(END_DATE, response.getEndDate()),
                () -> assertEquals(2L, response.getAffectedPendingRequestCount())
        );

        verify(carValidationService).getActiveCarAndVerifyOwner(CAR_ID, OWNER_ID);

        verify(rentalRepository).countPendingRentalsOverlappingPeriod(
                CAR_ID,
                START_DATE,
                END_DATE
        );

        verifyNoInteractions(carAvailabilityRepository, modelMapper);
    }

    @Test
    void shouldRejectConflictPreviewWhenDatesAreAlreadyUnavailable() {
        CarAvailabilityRequestDTO request = availabilityRequest(UnavailabilityReason.PERSONAL_USE);

        when(carValidationService.getActiveCarAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(createCar());

        when(validationService.isCarAvailable(CAR_ID, START_DATE, END_DATE))
                .thenReturn(false);

        DateUnavailableException exception = assertThrows(
                DateUnavailableException.class,
                () -> availabilityService.previewBlockConflicts(
                        CAR_ID,
                        OWNER_ID,
                        request
                )
        );

        assertEquals(
                "Car is already unavailable in this date range",
                exception.getMessage()
        );

        verify(rentalRepository, never()).countPendingRentalsOverlappingPeriod(
                anyLong(),
                any(LocalDate.class),
                any(LocalDate.class)
        );

        verifyNoInteractions(carAvailabilityRepository, modelMapper);
    }

    @Test
    void shouldReturnPaginatedAffectedPendingRequests() {
        CarAvailabilityRequestDTO request = availabilityRequest(UnavailabilityReason.MAINTENANCE);

        AvailabilityConflictRentalResponseDTO affectedRental = AvailabilityConflictRentalResponseDTO.builder()
                .rentalId(100L)
                .build();

        when(carValidationService.getActiveCarAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(createCar());

        when(validationService.isCarAvailable(CAR_ID, START_DATE, END_DATE))
                .thenReturn(true);

        when(rentalRepository.findPendingRentalsOverlappingPeriod(
                eq(CAR_ID),
                eq(START_DATE),
                eq(END_DATE),
                any(Pageable.class)
        ))
                .thenReturn(new PageImpl<>(List.of(affectedRental)));

        Page<AvailabilityConflictRentalResponseDTO> response = availabilityService.getBlockConflictDetails(
                CAR_ID,
                OWNER_ID,
                request,
                0,
                5
        );

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);

        verify(rentalRepository).findPendingRentalsOverlappingPeriod(
                eq(CAR_ID),
                eq(START_DATE),
                eq(END_DATE),
                pageableCaptor.capture()
        );

        Pageable capturedPageable = pageableCaptor.getValue();

        assertAll(
                () -> assertEquals(1, response.getTotalElements()),
                () -> assertSame(affectedRental, response.getContent().get(0)),
                () -> assertEquals(0, capturedPageable.getPageNumber()),
                () -> assertEquals(5, capturedPageable.getPageSize()),
                () -> assertEquals(
                        "createdAt: ASC",
                        capturedPageable.getSort().toString()
                )
        );
    }

    @Test
    void shouldBlockEveryDateInHalfOpenPeriodAndClosePendingRequests() {
        Car car = createCar();

        CarAvailabilityRequestDTO request = availabilityRequest(UnavailabilityReason.MAINTENANCE);

        when(carValidationService.getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(car);

        when(validationService.isCarAvailable(CAR_ID, START_DATE, END_DATE))
                .thenReturn(true);

        when(carAvailabilityRepository.saveAll(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(rentalRepository.markPendingRentalsAsUnavailableForBlockedPeriod(
                CAR_ID,
                START_DATE,
                END_DATE,
                BLOCKED_AT
        ))
                .thenReturn(2);

        when(modelMapper.map(any(CarAvailability.class), eq(CarAvailabilityResponseDTO.class)))
                .thenAnswer(invocation -> {
                    CarAvailability availability = invocation.getArgument(0);

                    return CarAvailabilityResponseDTO.builder()
                            .carId(availability.getCar().getId())
                            .unavailableDate(availability.getUnavailableDate())
                            .reason(availability.getReason())
                            .build();
                });

        CarAvailabilityBlockResponseDTO response =
                availabilityService.blockCarDates(
                        CAR_ID,
                        OWNER_ID,
                        request
                );

        ArgumentCaptor<List<CarAvailability>> availabilityCaptor = availabilityListCaptor();

        verify(carAvailabilityRepository).saveAll(availabilityCaptor.capture());

        List<CarAvailability> savedAvailabilities = availabilityCaptor.getValue();

        assertAll(
                () -> assertEquals(2, savedAvailabilities.size()),
                () -> assertSame(
                        car,
                        savedAvailabilities.get(0).getCar()
                ),
                () -> assertEquals(
                        START_DATE,
                        savedAvailabilities.get(0).getUnavailableDate()
                ),
                () -> assertEquals(
                        START_DATE.plusDays(1),
                        savedAvailabilities.get(1).getUnavailableDate()
                ),
                () -> assertEquals(
                        UnavailabilityReason.MAINTENANCE,
                        savedAvailabilities.get(0).getReason()
                ),
                () -> assertEquals(
                        UnavailabilityReason.MAINTENANCE,
                        savedAvailabilities.get(1).getReason()
                ),
                () -> assertEquals(2, response.getBlockedDates().size()),
                () -> assertEquals(
                        START_DATE,
                        response.getBlockedDates().get(0).getUnavailableDate()
                ),
                () -> assertEquals(
                        START_DATE.plusDays(1),
                        response.getBlockedDates().get(1).getUnavailableDate()
                ),
                () -> assertEquals(2, response.getAffectedPendingRequestCount())
        );

        verify(rentalRepository).markPendingRentalsAsUnavailableForBlockedPeriod(
                CAR_ID,
                START_DATE,
                END_DATE,
                BLOCKED_AT
        );
    }

    @Test
    void shouldRejectRentedReasonFromOwnerManagedRequest() {
        Car car = createCar();

        CarAvailabilityRequestDTO request = availabilityRequest(UnavailabilityReason.RENTED);

        when(carValidationService.getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(car);

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> availabilityService.blockCarDates(CAR_ID, OWNER_ID, request)
        );

        assertEquals(
                "RENTED availability can only be managed by the rental system",
                exception.getMessage()
        );

        verifyNoInteractions(
                validationService,
                carAvailabilityRepository,
                rentalRepository,
                modelMapper
        );
    }

    @Test
    void shouldRejectBlockingAlreadyUnavailablePeriod() {
        Car car = createCar();

        CarAvailabilityRequestDTO request = availabilityRequest(UnavailabilityReason.PERSONAL_USE);

        when(carValidationService.getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(car);

        when(validationService.isCarAvailable(CAR_ID, START_DATE, END_DATE))
                .thenReturn(false);

        DateUnavailableException exception = assertThrows(
                DateUnavailableException.class,
                () -> availabilityService.blockCarDates(CAR_ID, OWNER_ID, request)
        );

        assertEquals(
                "Car is already unavailable in this date range",
                exception.getMessage()
        );

        verify(carAvailabilityRepository, never()).saveAll(anyList());

        verifyNoInteractions(rentalRepository, modelMapper);
    }

    @Test
    void shouldBlockRentalDatesWithSystemManagedReason() {
        Car car = createCar();

        when(carValidationService.getCarOrThrow(CAR_ID))
                .thenReturn(car);

        when(validationService.isCarAvailable(CAR_ID, START_DATE, END_DATE))
                .thenReturn(true);

        when(carAvailabilityRepository.saveAll(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        availabilityService.blockCarDatesForRental(CAR_ID, START_DATE, END_DATE);

        ArgumentCaptor<List<CarAvailability>> availabilityCaptor = availabilityListCaptor();

        verify(carAvailabilityRepository).saveAll(availabilityCaptor.capture());

        List<CarAvailability> savedAvailabilities = availabilityCaptor.getValue();

        assertAll(
                () -> assertEquals(2, savedAvailabilities.size()),
                () -> assertEquals(
                        START_DATE,
                        savedAvailabilities.get(0).getUnavailableDate()
                ),
                () -> assertEquals(
                        START_DATE.plusDays(1),
                        savedAvailabilities.get(1).getUnavailableDate()
                ),
                () -> assertTrue(
                        savedAvailabilities.stream()
                                .allMatch(availability -> availability.getReason() == UnavailabilityReason.RENTED)
                )
        );

        verifyNoInteractions(rentalRepository, modelMapper);
    }

    @Test
    void shouldUnblockOwnerManagedDates() {
        when(carValidationService.getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(createCar());

        when(validationService.isCarAvailable(CAR_ID, START_DATE, END_DATE))
                .thenReturn(false);

        when(carAvailabilityRepository.existsUnavailableDateForCarInPeriodWithReason(
                CAR_ID,
                START_DATE,
                END_DATE,
                UnavailabilityReason.RENTED
        ))
                .thenReturn(false);

        availabilityService.unblockCarDates(
                CAR_ID,
                OWNER_ID,
                START_DATE,
                END_DATE
        );

        verify(carAvailabilityRepository).deleteUnavailableDatesForCarInPeriodExcludingReason(
                CAR_ID,
                START_DATE,
                END_DATE,
                UnavailabilityReason.RENTED
        );
    }

    @Test
    void shouldRejectUnblockingPeriodThatIsAlreadyAvailable() {
        when(carValidationService.getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(createCar());

        when(validationService.isCarAvailable(CAR_ID, START_DATE, END_DATE))
                .thenReturn(true);

        when(carAvailabilityRepository.existsUnavailableDateForCarInPeriodWithReason(CAR_ID, START_DATE, END_DATE, UnavailabilityReason.RENTED))
                .thenReturn(false);

        DateUnavailableException exception = assertThrows(
                DateUnavailableException.class,
                () -> availabilityService.unblockCarDates(
                        CAR_ID,
                        OWNER_ID,
                        START_DATE,
                        END_DATE
                )
        );

        assertEquals(
                "Car is not unavailable in this date range",
                exception.getMessage()
        );

        verify(carAvailabilityRepository, never()).deleteUnavailableDatesForCarInPeriodExcludingReason(
                anyLong(),
                any(LocalDate.class),
                any(LocalDate.class),
                any(UnavailabilityReason.class)
        );
    }

    @Test
    void shouldRejectManualUnblockingWhenPeriodContainsRentedDate() {
        when(carValidationService.getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(createCar());

        when(validationService.isCarAvailable(CAR_ID, START_DATE, END_DATE))
                .thenReturn(false);

        when(carAvailabilityRepository.existsUnavailableDateForCarInPeriodWithReason(
                        CAR_ID,
                        START_DATE,
                        END_DATE,
                        UnavailabilityReason.RENTED
                )
        )
                .thenReturn(true);

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> availabilityService.unblockCarDates(
                        CAR_ID,
                        OWNER_ID,
                        START_DATE,
                        END_DATE
                )
        );

        assertEquals(
                "Dates reserved by a rental cannot be manually unblocked",
                exception.getMessage()
        );

        verify(carAvailabilityRepository, never())
                .deleteUnavailableDatesForCarInPeriodExcludingReason(
                        anyLong(),
                        any(LocalDate.class),
                        any(LocalDate.class),
                        any(UnavailabilityReason.class)
                );
    }

    @Test
    void shouldInternallyUnblockOnlyRentedDates() {
        availabilityService.unblockCarDatesInternal(CAR_ID, START_DATE, END_DATE);

        verify(carAvailabilityRepository).deleteUnavailableDatesForCarInPeriodWithReason(
                CAR_ID,
                START_DATE,
                END_DATE,
                UnavailabilityReason.RENTED
        );

        verifyNoInteractions(
                carValidationService,
                validationService,
                rentalRepository,
                modelMapper
        );
    }

    private Car createCar() {
        return Car.builder()
                .id(CAR_ID)
                .build();
    }

    private CarAvailabilityRequestDTO availabilityRequest(UnavailabilityReason reason) {
        return CarAvailabilityRequestDTO.builder()
                .startDate(START_DATE)
                .endDate(END_DATE)
                .reason(reason)
                .build();
    }

    @SuppressWarnings("unchecked")
    private ArgumentCaptor<List<CarAvailability>> availabilityListCaptor() {
        return ArgumentCaptor.forClass(List.class);
    }
}
