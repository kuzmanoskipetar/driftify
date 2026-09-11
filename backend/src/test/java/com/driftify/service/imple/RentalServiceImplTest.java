package com.driftify.service.imple;

import com.driftify.exception.InvalidOperationException;
import com.driftify.exception.InvalidStatusUpdateException;
import com.driftify.exception.UnauthorizedRentalAccessException;
import com.driftify.model.Car;
import com.driftify.model.Rental;
import com.driftify.model.User;
import com.driftify.model.dto.RentalStatusResponseDTO;
import com.driftify.model.dto.RentalStatusUpdateDTO;
import com.driftify.model.enumeration.RentalStatus;
import com.driftify.repository.RentalRepository;
import com.driftify.service.CarAvailabilityService;
import com.driftify.service.CarAvailabilityValidationService;
import com.driftify.service.CarValidationService;
import com.driftify.service.UserValidationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;

import java.time.*;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RentalServiceImplTest {

    private static final Long OWNER_ID = 1L;
    private static final Long RENTER_ID = 2L;
    private static final Long UNRELATED_USER_ID = 3L;
    private static final Long CAR_ID = 10L;
    private static final Long RENTAL_ID = 100L;

    private static final Instant FIXED_INSTANT =
            Instant.parse("2026-06-10T10:15:30Z");

    private static final LocalDate FIXED_DATE =
            LocalDate.of(2026, 6, 10);

    private static final LocalDateTime FIXED_DATE_TIME =
            LocalDateTime.of(2026, 6, 10, 10, 15, 30);

    @Mock
    private RentalRepository rentalRepository;

    @Mock
    private CarValidationService carValidationService;

    @Mock
    private UserValidationService userValidationService;

    @Mock
    private CarAvailabilityValidationService availabilityValidationService;

    @Mock
    private CarAvailabilityService availabilityService;

    @Mock
    private ModelMapper modelMapper;

    private RentalServiceImpl rentalService;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(
                FIXED_INSTANT,
                ZoneOffset.UTC
        );

        rentalService = new RentalServiceImpl(
                rentalRepository,
                carValidationService,
                userValidationService,
                availabilityValidationService,
                availabilityService,
                modelMapper,
                fixedClock
        );
    }

    @Test
    void shouldAllowRenterToCancelApprovedRentalTwoDaysBeforePickup() {
        Rental rental = createRental(
                RentalStatus.APPROVED,
                FIXED_DATE.plusDays(2),
                FIXED_DATE.plusDays(5)
        );

        prepareSuccessfulStatusUpdate(rental);

        RentalStatusResponseDTO response = rentalService.updateRentalStatus(
                RENTAL_ID,
                RENTER_ID,
                statusUpdateTo(RentalStatus.CANCELLED)
        );

        assertEquals(RentalStatus.APPROVED, response.getOldStatus());
        assertEquals(RentalStatus.CANCELLED, rental.getStatus());
        assertEquals(FIXED_DATE_TIME, rental.getStatusUpdatedAt());

        verify(availabilityService).unblockCarDatesInternal(
                CAR_ID,
                rental.getStartDate(),
                rental.getEndDate()
        );
    }

    @Test
    void shouldRejectRenterCancellationOneDayBeforePickup() {
        Rental rental = createRental(
                RentalStatus.APPROVED,
                FIXED_DATE.plusDays(1),
                FIXED_DATE.plusDays(4)
        );

        when(rentalRepository.findByIdForStatusUpdate(RENTAL_ID))
                .thenReturn(Optional.of(rental));

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> rentalService.updateRentalStatus(
                        RENTAL_ID,
                        RENTER_ID,
                        statusUpdateTo(RentalStatus.CANCELLED)
                )
        );

        assertEquals(
                "Approved rentals cannot be cancelled on the day before pickup or later",
                exception.getMessage()
        );
        assertEquals(RentalStatus.APPROVED, rental.getStatus());

        verify(rentalRepository, never()).save(any(Rental.class));
        verify(availabilityService, never()).unblockCarDatesInternal(
                any(),
                any(),
                any()
        );
    }

    @Test
    void shouldRejectPickupBeforeRentalStartDate() {
        Rental rental = createRental(
                RentalStatus.APPROVED,
                FIXED_DATE.plusDays(1),
                FIXED_DATE.plusDays(4)
        );

        when(rentalRepository.findByIdForStatusUpdate(RENTAL_ID))
                .thenReturn(Optional.of(rental));

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> rentalService.updateRentalStatus(
                        RENTAL_ID,
                        OWNER_ID,
                        statusUpdateTo(RentalStatus.PICKED_UP)
                )
        );

        assertEquals(
                "The rental cannot be marked as picked up before the pickup date",
                exception.getMessage()
        );
        assertEquals(RentalStatus.APPROVED, rental.getStatus());

        verify(rentalRepository, never()).save(any(Rental.class));
    }

    @Test
    void shouldAllowPickupOnRentalStartDateAndRecordTimestamp() {
        Rental rental = createRental(
                RentalStatus.APPROVED,
                FIXED_DATE,
                FIXED_DATE.plusDays(3)
        );

        prepareSuccessfulStatusUpdate(rental);

        RentalStatusResponseDTO response = rentalService.updateRentalStatus(
                RENTAL_ID,
                OWNER_ID,
                statusUpdateTo(RentalStatus.PICKED_UP)
        );

        assertEquals(RentalStatus.APPROVED, response.getOldStatus());
        assertEquals(RentalStatus.PICKED_UP, rental.getStatus());
        assertEquals(FIXED_DATE_TIME, rental.getStatusUpdatedAt());
        assertEquals(FIXED_DATE_TIME, rental.getPickedUpAt());
    }

    @Test
    void shouldAllowEarlyReturnAndRecordTimestamp() {
        Rental rental = createRental(
                RentalStatus.PICKED_UP,
                FIXED_DATE.minusDays(2),
                FIXED_DATE.plusDays(3)
        );

        prepareSuccessfulStatusUpdate(rental);

        RentalStatusResponseDTO response = rentalService.updateRentalStatus(
                RENTAL_ID,
                OWNER_ID,
                statusUpdateTo(RentalStatus.RETURNED)
        );

        assertEquals(RentalStatus.PICKED_UP, response.getOldStatus());
        assertEquals(RentalStatus.RETURNED, rental.getStatus());
        assertEquals(FIXED_DATE_TIME, rental.getStatusUpdatedAt());
        assertEquals(FIXED_DATE_TIME, rental.getReturnedAt());
    }

    @Test
    void shouldAllowImmediateCompletionAfterReturnAndRecordTimestamp() {
        Rental rental = createRental(
                RentalStatus.RETURNED,
                FIXED_DATE.minusDays(2),
                FIXED_DATE.plusDays(3)
        );

        prepareSuccessfulStatusUpdate(rental);

        RentalStatusResponseDTO response = rentalService.updateRentalStatus(
                RENTAL_ID,
                OWNER_ID,
                statusUpdateTo(RentalStatus.COMPLETED)
        );

        assertEquals(RentalStatus.RETURNED, response.getOldStatus());
        assertEquals(RentalStatus.COMPLETED, rental.getStatus());
        assertEquals(FIXED_DATE_TIME, rental.getStatusUpdatedAt());
        assertEquals(FIXED_DATE_TIME, rental.getCompletedAt());
    }

    @Test
    void shouldAllowOwnerToApprovePendingRentalAndReserveDates() {
        Rental rental = createRental(
                RentalStatus.PENDING,
                FIXED_DATE.plusDays(2),
                FIXED_DATE.plusDays(5)
        );

        prepareSuccessfulStatusUpdate(rental);

        RentalStatusResponseDTO response = rentalService.updateRentalStatus(
                RENTAL_ID,
                OWNER_ID,
                statusUpdateTo(RentalStatus.APPROVED)
        );

        assertEquals(RentalStatus.PENDING, response.getOldStatus());
        assertEquals(RentalStatus.APPROVED, rental.getStatus());
        assertEquals(FIXED_DATE_TIME, rental.getStatusUpdatedAt());

        verify(availabilityService).blockCarDatesForRental(
                CAR_ID,
                rental.getStartDate(),
                rental.getEndDate()
        );

        verify(rentalRepository)
                .markOverlappingPendingRentalsAsUnavailable(
                        CAR_ID,
                        RENTAL_ID,
                        rental.getStartDate(),
                        rental.getEndDate(),
                        RentalStatus.PENDING,
                        RentalStatus.UNAVAILABLE,
                        FIXED_DATE_TIME
                );
    }

    @Test
    void shouldRejectRentalApprovalByRenter() {
        Rental rental = createRental(
                RentalStatus.PENDING,
                FIXED_DATE.plusDays(2),
                FIXED_DATE.plusDays(5)
        );

        when(rentalRepository.findByIdForStatusUpdate(RENTAL_ID))
                .thenReturn(Optional.of(rental));

        UnauthorizedRentalAccessException exception = assertThrows(
                UnauthorizedRentalAccessException.class,
                () -> rentalService.updateRentalStatus(
                        RENTAL_ID,
                        RENTER_ID,
                        statusUpdateTo(RentalStatus.APPROVED)
                )
        );

        assertEquals(
                "Only the car owner can update rental status",
                exception.getMessage()
        );
        assertEquals(RentalStatus.PENDING, rental.getStatus());

        verify(rentalRepository, never()).save(any(Rental.class));
        verifyNoInteractions(availabilityService);
    }

    @Test
    void shouldRejectApprovedRentalCancellationByUnrelatedUser() {
        Rental rental = createRental(
                RentalStatus.APPROVED,
                FIXED_DATE.plusDays(2),
                FIXED_DATE.plusDays(5)
        );

        when(rentalRepository.findByIdForStatusUpdate(RENTAL_ID))
                .thenReturn(Optional.of(rental));

        UnauthorizedRentalAccessException exception = assertThrows(
                UnauthorizedRentalAccessException.class,
                () -> rentalService.updateRentalStatus(
                        RENTAL_ID,
                        UNRELATED_USER_ID,
                        statusUpdateTo(RentalStatus.CANCELLED)
                )
        );

        assertEquals(
                "You are not authorized to cancel this rental",
                exception.getMessage()
        );
        assertEquals(RentalStatus.APPROVED, rental.getStatus());

        verify(rentalRepository, never()).save(any(Rental.class));
        verifyNoInteractions(availabilityService);
    }

    @Test
    void shouldRejectPendingRentalCancellationByOwner() {
        Rental rental = createRental(
                RentalStatus.PENDING,
                FIXED_DATE.plusDays(2),
                FIXED_DATE.plusDays(5)
        );

        when(rentalRepository.findByIdForStatusUpdate(RENTAL_ID))
                .thenReturn(Optional.of(rental));

        UnauthorizedRentalAccessException exception = assertThrows(
                UnauthorizedRentalAccessException.class,
                () -> rentalService.updateRentalStatus(
                        RENTAL_ID,
                        OWNER_ID,
                        statusUpdateTo(RentalStatus.CANCELLED)
                )
        );

        assertEquals(
                "You are not authorized to cancel this rental",
                exception.getMessage()
        );
        assertEquals(RentalStatus.PENDING, rental.getStatus());

        verify(rentalRepository, never()).save(any(Rental.class));
        verifyNoInteractions(availabilityService);
    }

    @Test
    void shouldAllowRenterToCancelPendingRentalWithoutReleasingDates() {
        Rental rental = createRental(
                RentalStatus.PENDING,
                FIXED_DATE.plusDays(2),
                FIXED_DATE.plusDays(5)
        );

        prepareSuccessfulStatusUpdate(rental);

        RentalStatusResponseDTO response = rentalService.updateRentalStatus(
                RENTAL_ID,
                RENTER_ID,
                statusUpdateTo(RentalStatus.CANCELLED)
        );

        assertEquals(RentalStatus.PENDING, response.getOldStatus());
        assertEquals(RentalStatus.CANCELLED, rental.getStatus());
        assertEquals(FIXED_DATE_TIME, rental.getStatusUpdatedAt());

        verifyNoInteractions(availabilityService);
    }

    @Test
    void shouldRejectTransitionToCurrentStatus() {
        Rental rental = createRental(
                RentalStatus.PENDING,
                FIXED_DATE.plusDays(2),
                FIXED_DATE.plusDays(5)
        );

        when(rentalRepository.findByIdForStatusUpdate(RENTAL_ID))
                .thenReturn(Optional.of(rental));

        InvalidStatusUpdateException exception = assertThrows(
                InvalidStatusUpdateException.class,
                () -> rentalService.updateRentalStatus(
                        RENTAL_ID,
                        OWNER_ID,
                        statusUpdateTo(RentalStatus.PENDING)
                )
        );

        assertEquals(
                "New status must be different from current status",
                exception.getMessage()
        );
        assertEquals(RentalStatus.PENDING, rental.getStatus());

        verify(rentalRepository, never()).save(any(Rental.class));
        verifyNoInteractions(availabilityService);
    }

    @Test
    void shouldRejectSkippingRequiredRentalStates() {
        Rental rental = createRental(
                RentalStatus.APPROVED,
                FIXED_DATE,
                FIXED_DATE.plusDays(3)
        );

        when(rentalRepository.findByIdForStatusUpdate(RENTAL_ID))
                .thenReturn(Optional.of(rental));

        InvalidStatusUpdateException exception = assertThrows(
                InvalidStatusUpdateException.class,
                () -> rentalService.updateRentalStatus(
                        RENTAL_ID,
                        OWNER_ID,
                        statusUpdateTo(RentalStatus.COMPLETED)
                )
        );

        assertTrue(
                exception.getMessage().startsWith(
                        "Cannot transition from APPROVED to COMPLETED"
                )
        );
        assertEquals(RentalStatus.APPROVED, rental.getStatus());

        verify(rentalRepository, never()).save(any(Rental.class));
        verifyNoInteractions(availabilityService);
    }

    @ParameterizedTest
    @EnumSource(
            value = RentalStatus.class,
            names = {
                    "REJECTED",
                    "UNAVAILABLE",
                    "EXPIRED",
                    "COMPLETED",
                    "CANCELLED"
            }
    )
    void shouldRejectTransitionFromTerminalStatus(RentalStatus terminalStatus) {
        Rental rental = createRental(
                terminalStatus,
                FIXED_DATE.minusDays(3),
                FIXED_DATE.minusDays(1)
        );

        when(rentalRepository.findByIdForStatusUpdate(RENTAL_ID))
                .thenReturn(Optional.of(rental));

        assertThrows(
                InvalidStatusUpdateException.class,
                () -> rentalService.updateRentalStatus(
                        RENTAL_ID,
                        OWNER_ID,
                        statusUpdateTo(RentalStatus.APPROVED)
                )
        );

        assertEquals(terminalStatus, rental.getStatus());

        verify(rentalRepository, never()).save(any(Rental.class));
        verifyNoInteractions(availabilityService);
    }

    private Rental createRental(
            RentalStatus status,
            LocalDate startDate,
            LocalDate endDate
    ) {
        User owner = User.builder()
                .id(OWNER_ID)
                .build();

        User renter = User.builder()
                .id(RENTER_ID)
                .build();

        Car car = Car.builder()
                .id(CAR_ID)
                .owner(owner)
                .build();

        return Rental.builder()
                .id(RENTAL_ID)
                .car(car)
                .renter(renter)
                .startDate(startDate)
                .endDate(endDate)
                .status(status)
                .build();
    }

    private RentalStatusUpdateDTO statusUpdateTo(RentalStatus newStatus) {
        return RentalStatusUpdateDTO.builder()
                .status(newStatus)
                .build();
    }

    private void prepareSuccessfulStatusUpdate(Rental rental) {
        when(rentalRepository.findByIdForStatusUpdate(RENTAL_ID))
                .thenReturn(Optional.of(rental));

        when(rentalRepository.save(rental))
                .thenReturn(rental);

        when(modelMapper.map(
                rental,
                RentalStatusResponseDTO.class
        )).thenAnswer(invocation ->
                RentalStatusResponseDTO.builder()
                        .newStatus(rental.getStatus())
                        .updatedAt(rental.getStatusUpdatedAt())
                        .build()
        );
    }
}