package com.driftify.rental.service.impl;

import com.driftify.exception.*;
import com.driftify.car.availability.exception.DateUnavailableException;
import com.driftify.car.listing.model.Car;
import com.driftify.rental.model.Rental;
import com.driftify.rental.exception.*;
import com.driftify.user.model.User;
import com.driftify.rental.dto.RentalRequestDTO;
import com.driftify.rental.dto.RentalResponseDTO;
import com.driftify.rental.dto.RentalStatusResponseDTO;
import com.driftify.rental.dto.RentalStatusUpdateDTO;
import com.driftify.payment.model.enumeration.PaymentStatus;
import com.driftify.rental.model.enumeration.RentalCancellationReason;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.rental.repository.RentalRepository;
import com.driftify.car.availability.service.CarAvailabilityService;
import com.driftify.car.availability.service.CarAvailabilityValidationService;
import com.driftify.car.listing.service.CarValidationService;
import com.driftify.payment.service.PaymentService;
import com.driftify.user.service.UserValidationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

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
            Instant.parse("2026-06-10T15:15:30Z");

    private static final LocalDate FIXED_DATE =
            LocalDate.of(2026, 6, 10);

    private static final LocalDateTime FIXED_DATE_TIME =
            LocalDateTime.of(2026, 6, 10, 15, 15, 30);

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
    private PaymentService paymentService;

    @Mock
    private RentalStatusHistoryService historyService;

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
                paymentService,
                historyService,
                modelMapper,
                fixedClock
        );

        lenient().when(userValidationService.getUserOrThrow(anyLong()))
                .thenAnswer(invocation -> User.builder()
                        .id(invocation.getArgument(0))
                        .build());
    }

    @Test
    void shouldAllowRenterToCancelApprovedRentalTwoDaysBeforePickup() {
        Rental rental = createRental(
                RentalStatus.APPROVED,
                FIXED_DATE.plusDays(2),
                FIXED_DATE.plusDays(5)
        );

        prepareCarLockForCancellation();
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

        verify(paymentService).handlePaymentForRentalCancellation(
                RENTAL_ID,
                FIXED_DATE_TIME
        );

        verify(historyService).recordUserTransition(
                eq(rental),
                eq(RentalStatus.APPROVED),
                eq(RentalStatus.CANCELLED),
                argThat(user -> user.getId().equals(RENTER_ID)),
                eq(RentalCancellationReason.CHANGE_OF_PLANS),
                isNull(),
                eq(FIXED_DATE_TIME)
        );
    }

    @Test
    void shouldNormalizeAndRecordCancellationDetails() {
        Rental rental = createRental(
                RentalStatus.APPROVED,
                FIXED_DATE.plusDays(2),
                FIXED_DATE.plusDays(5)
        );

        RentalStatusUpdateDTO updateDTO = RentalStatusUpdateDTO.builder()
                .status(RentalStatus.CANCELLED)
                .cancellationReason(RentalCancellationReason.OTHER)
                .cancellationDetails("  Family emergency  ")
                .build();

        prepareCarLockForCancellation();
        prepareSuccessfulStatusUpdate(rental);

        rentalService.updateRentalStatus(RENTAL_ID, RENTER_ID, updateDTO);

        verify(historyService).recordUserTransition(
                eq(rental),
                eq(RentalStatus.APPROVED),
                eq(RentalStatus.CANCELLED),
                argThat(user -> user.getId().equals(RENTER_ID)),
                eq(RentalCancellationReason.OTHER),
                eq("Family emergency"),
                eq(FIXED_DATE_TIME)
        );
    }

    @Test
    void shouldRejectCancellationWithoutReason() {
        RentalStatusUpdateDTO updateDTO = RentalStatusUpdateDTO.builder()
                .status(RentalStatus.CANCELLED)
                .build();

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> rentalService.updateRentalStatus(RENTAL_ID, RENTER_ID, updateDTO)
        );

        assertEquals("Cancellation reason is required", exception.getMessage());

        verifyNoInteractions(rentalRepository, historyService);
    }

    @Test
    void shouldRejectCancellationInformationForNonCancellationTransition() {
        RentalStatusUpdateDTO updateDTO = RentalStatusUpdateDTO.builder()
                .status(RentalStatus.APPROVED)
                .cancellationReason(RentalCancellationReason.VEHICLE_UNAVAILABLE)
                .build();

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> rentalService.updateRentalStatus(RENTAL_ID, OWNER_ID, updateDTO)
        );

        assertEquals(
                "Cancellation information is allowed only when cancelling a rental",
                exception.getMessage()
        );

        verifyNoInteractions(rentalRepository, historyService);
    }

    @Test
    void shouldRejectRenterCancellationOneDayBeforePickup() {
        Rental rental = createRental(
                RentalStatus.APPROVED,
                FIXED_DATE,
                FIXED_DATE.plusDays(4)
        );
        rental.setScheduledPickupAt(FIXED_DATE_TIME.plusMinutes(1));

        prepareCarLockForCancellation();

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
    void shouldAllowApprovalOnPickupDate() {
        Rental rental = createRental(
                RentalStatus.PENDING,
                FIXED_DATE,
                FIXED_DATE.plusDays(3)
        );

        prepareCarLockForApproval();
        prepareSuccessfulStatusUpdate(rental);

        RentalStatusResponseDTO response = rentalService.updateRentalStatus(
                RENTAL_ID,
                OWNER_ID,
                statusUpdateTo(RentalStatus.APPROVED)
        );

        assertAll(
                () -> assertEquals(RentalStatus.APPROVED, rental.getStatus()),
                () -> assertEquals(FIXED_DATE_TIME, rental.getStatusUpdatedAt()),
                () -> assertEquals(RentalStatus.PENDING, response.getOldStatus()),
                () -> assertEquals(RentalStatus.APPROVED, response.getNewStatus())
        );

        verify(availabilityService).blockCarDatesForRental(
                CAR_ID,
                FIXED_DATE,
                FIXED_DATE.plusDays(3)
        );

        verify(paymentService).createPaymentForApprovedRental(rental);

        verify(rentalRepository).markOverlappingPendingRentalsAsUnavailable(
                CAR_ID,
                RENTAL_ID,
                FIXED_DATE,
                FIXED_DATE.plusDays(3),
                FIXED_DATE_TIME
        );
    }

    @Test
    void shouldRejectApprovalAfterPickupDate() {
        Rental rental = createRental(
                RentalStatus.PENDING,
                FIXED_DATE.minusDays(1),
                FIXED_DATE.plusDays(2)
        );

        prepareCarLockForApproval();

        when(rentalRepository.findByIdForStatusUpdate(RENTAL_ID))
                .thenReturn(Optional.of(rental));

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> rentalService.updateRentalStatus(RENTAL_ID, OWNER_ID, statusUpdateTo(RentalStatus.APPROVED))
        );

        assertAll(
                () -> assertEquals("The rental cannot be approved after the pickup date", exception.getMessage()),
                () -> assertEquals(RentalStatus.PENDING, rental.getStatus()),
                () -> assertNull(rental.getStatusUpdatedAt())
        );

        verify(rentalRepository, never()).save(any(Rental.class));
        verifyNoInteractions(availabilityService, modelMapper);
    }

    @ParameterizedTest
    @MethodSource("returnDatesAtOrBeforeCurrentDate")
    void shouldRejectPickupOnOrAfterScheduledReturnTime(LocalDate returnDate) {
        Rental rental = createRental(
                RentalStatus.APPROVED,
                returnDate.minusDays(2),
                returnDate
        );

        when(rentalRepository.findByIdForStatusUpdate(RENTAL_ID))
                .thenReturn(Optional.of(rental));

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> rentalService.updateRentalStatus(RENTAL_ID, OWNER_ID, statusUpdateTo(RentalStatus.PICKED_UP))
        );

        assertAll(
                () -> assertEquals("The rental cannot be marked as picked up on or after the scheduled return time", exception.getMessage()),
                () -> assertEquals(RentalStatus.APPROVED, rental.getStatus()),
                () -> assertNull(rental.getStatusUpdatedAt()),
                () -> assertNull(rental.getPickedUpAt())
        );

        verify(rentalRepository, never()).save(any(Rental.class));
        verifyNoInteractions(availabilityService, modelMapper);
    }

    @Test
    void shouldRejectPickupBeforeScheduledPickupTime() {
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
                "The rental cannot be marked as picked up before the scheduled pickup time",
                exception.getMessage()
        );
        assertEquals(RentalStatus.APPROVED, rental.getStatus());

        verify(rentalRepository, never()).save(any(Rental.class));
    }

    @Test
    void shouldAllowPickupAfterScheduledPickupTimeAndRecordTimestamp() {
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

        verify(paymentService).verifyRentalIsPaid(RENTAL_ID);
    }

    @Test
    void shouldRejectPickupWhenPaymentIsNotCompleted() {
        Rental rental = createRental(
                RentalStatus.APPROVED,
                FIXED_DATE,
                FIXED_DATE.plusDays(3)
        );

        when(rentalRepository.findByIdForStatusUpdate(RENTAL_ID))
                .thenReturn(Optional.of(rental));

        doThrow(new InvalidOperationException(
                "The rental cannot be picked up until payment is completed"
        )).when(paymentService).verifyRentalIsPaid(RENTAL_ID);

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> rentalService.updateRentalStatus(
                        RENTAL_ID,
                        OWNER_ID,
                        statusUpdateTo(RentalStatus.PICKED_UP)
                )
        );

        assertAll(
                () -> assertEquals("The rental cannot be picked up until payment is completed", exception.getMessage()),
                () -> assertEquals(RentalStatus.APPROVED, rental.getStatus()),
                () -> assertNull(rental.getStatusUpdatedAt()),
                () -> assertNull(rental.getPickedUpAt())
        );

        verify(paymentService).verifyRentalIsPaid(RENTAL_ID);
        verify(rentalRepository, never()).save(any(Rental.class));
        verifyNoInteractions(availabilityService, modelMapper);
    }

    @Test
    void shouldAllowEarlyReturnWithoutStartingRefundAndRecordTimestamp() {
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

        verifyNoInteractions(paymentService);
    }

    @Test
    void shouldAllowImmediateCompletionWithoutStartingRefundAndRecordTimestamp() {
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

        verifyNoInteractions(paymentService);
    }

    @Test
    void shouldAllowOwnerToCancelApprovedRentalAndReleaseDates() {
        LocalDate startDate = FIXED_DATE.plusDays(2);
        LocalDate endDate = FIXED_DATE.plusDays(5);

        Rental rental = createRental(
                RentalStatus.APPROVED,
                startDate,
                endDate
        );

        prepareCarLockForCancellation();
        prepareSuccessfulStatusUpdate(rental);

        RentalStatusResponseDTO response = rentalService.updateRentalStatus(
                RENTAL_ID,
                OWNER_ID,
                statusUpdateTo(RentalStatus.CANCELLED)
        );

        assertAll(
                () -> assertEquals(RentalStatus.CANCELLED, rental.getStatus()),
                () -> assertEquals(FIXED_DATE_TIME, rental.getStatusUpdatedAt()),
                () -> assertEquals(RentalStatus.APPROVED, response.getOldStatus()),
                () -> assertEquals(RentalStatus.CANCELLED, response.getNewStatus())
        );

        InOrder lockOrder = inOrder(rentalRepository, carValidationService);

        lockOrder.verify(rentalRepository).findCarIdByRentalId(RENTAL_ID);
        lockOrder.verify(carValidationService).getCarForUpdateOrThrow(CAR_ID);
        lockOrder.verify(rentalRepository).findByIdForStatusUpdate(RENTAL_ID);

        verify(availabilityService).unblockCarDatesInternal(CAR_ID, startDate, endDate);
        verify(paymentService).handlePaymentForRentalCancellation(RENTAL_ID, FIXED_DATE_TIME);
    }

    @Test
    void shouldAllowOwnerToRejectPendingRentalWithoutChangingAvailability() {
        Rental rental = createRental(
                RentalStatus.PENDING,
                FIXED_DATE.plusDays(2),
                FIXED_DATE.plusDays(5)
        );

        prepareSuccessfulStatusUpdate(rental);

        RentalStatusResponseDTO response = rentalService.updateRentalStatus(
                RENTAL_ID,
                OWNER_ID,
                statusUpdateTo(RentalStatus.REJECTED)
        );

        assertAll(
                () -> assertEquals(RentalStatus.REJECTED, rental.getStatus()),
                () -> assertEquals(FIXED_DATE_TIME, rental.getStatusUpdatedAt()),
                () -> assertEquals(RentalStatus.PENDING, response.getOldStatus()),
                () -> assertEquals(RentalStatus.REJECTED, response.getNewStatus())
        );

        verifyNoInteractions(availabilityService);

        verify(rentalRepository, never())
                .markOverlappingPendingRentalsAsUnavailable(
                        anyLong(),
                        anyLong(),
                        any(LocalDate.class),
                        any(LocalDate.class),
                        any(LocalDateTime.class)
                );
    }

    @Test
    void shouldRejectStatusUpdateWhenRentalDoesNotExist() {
        when(rentalRepository.findCarIdByRentalId(RENTAL_ID))
                .thenReturn(Optional.empty());

        RentalNotFoundException exception = assertThrows(
                RentalNotFoundException.class,
                () -> rentalService.updateRentalStatus(RENTAL_ID, OWNER_ID, statusUpdateTo(RentalStatus.APPROVED))
        );

        assertEquals("Rental not found", exception.getMessage());

        verify(userValidationService).getUserOrThrow(OWNER_ID);
        verify(rentalRepository).findCarIdByRentalId(RENTAL_ID);
        verify(rentalRepository, never()).findByIdForStatusUpdate(anyLong());
        verifyNoMoreInteractions(rentalRepository);

        verifyNoInteractions(carValidationService, availabilityService, modelMapper);
    }

    @Test
    void shouldAllowOwnerToApprovePendingRentalAndReserveDates() {
        Rental rental = createRental(
                RentalStatus.PENDING,
                FIXED_DATE.plusDays(2),
                FIXED_DATE.plusDays(5)
        );

        prepareCarLockForApproval();
        prepareSuccessfulStatusUpdate(rental);

        RentalStatusResponseDTO response = rentalService.updateRentalStatus(
                RENTAL_ID,
                OWNER_ID,
                statusUpdateTo(RentalStatus.APPROVED)
        );

        assertEquals(RentalStatus.PENDING, response.getOldStatus());
        assertEquals(RentalStatus.APPROVED, rental.getStatus());
        assertEquals(FIXED_DATE_TIME, rental.getStatusUpdatedAt());

        verify(rentalRepository).findCarIdByRentalId(RENTAL_ID);
        verify(carValidationService).getActiveCarForUpdateOrThrow(CAR_ID);
        verify(rentalRepository).findByIdForStatusUpdate(RENTAL_ID);

        verify(availabilityService).blockCarDatesForRental(
                CAR_ID,
                rental.getStartDate(),
                rental.getEndDate()
        );

        verify(paymentService).createPaymentForApprovedRental(rental);

        verify(rentalRepository)
                .markOverlappingPendingRentalsAsUnavailable(
                        CAR_ID,
                        RENTAL_ID,
                        rental.getStartDate(),
                        rental.getEndDate(),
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

        prepareCarLockForApproval();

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

        prepareCarLockForCancellation();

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

        prepareCarLockForCancellation();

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

        prepareCarLockForCancellation();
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
                    "CANCELLED",
                    "NO_SHOW"
            }
    )
    void shouldRejectTransitionFromTerminalStatus(RentalStatus terminalStatus) {
        Rental rental = createRental(
                terminalStatus,
                FIXED_DATE.minusDays(3),
                FIXED_DATE.minusDays(1)
        );

        prepareCarLockForApproval();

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

    @Test
    void shouldCreateRentalWithCalculatedDaysAndPriceSnapshot() {
        User owner = User.builder()
                .id(OWNER_ID)
                .build();

        User renter = User.builder()
                .id(RENTER_ID)
                .build();

        Car car = createCar(owner, "50.00");

        RentalRequestDTO request = rentalRequest(
                FIXED_DATE.plusDays(2),
                FIXED_DATE.plusDays(5)
        );

        RentalResponseDTO expectedResponse =
                RentalResponseDTO.builder()
                        .id(RENTAL_ID)
                        .build();

        prepareRentalParticipants(car, renter);

        when(availabilityValidationService.isCarAvailable(
                CAR_ID,
                request.getStartDate(),
                request.getEndDate()
        )).thenReturn(true);

        prepareSuccessfulRentalPersistence(expectedResponse);

        RentalResponseDTO actualResponse = rentalService.createRental(RENTER_ID, request);

        ArgumentCaptor<Rental> rentalCaptor = ArgumentCaptor.forClass(Rental.class);

        verify(rentalRepository).saveAndFlush(rentalCaptor.capture());

        Rental savedRental = rentalCaptor.getValue();

        assertSame(expectedResponse, actualResponse);
        assertSame(car, savedRental.getCar());
        assertSame(renter, savedRental.getRenter());
        assertEquals(request.getStartDate(), savedRental.getStartDate());
        assertEquals(request.getEndDate(), savedRental.getEndDate());
        assertEquals(request.getStartDate().atTime(14, 0), savedRental.getScheduledPickupAt());
        assertEquals(request.getEndDate().atTime(10, 0), savedRental.getScheduledReturnAt());
        assertEquals(new BigDecimal("50.00"), savedRental.getDailyRate());
        assertEquals(3L, savedRental.getTotalDays());
        assertEquals(new BigDecimal("150.00"), savedRental.getTotalPrice());
        assertEquals(RentalStatus.PENDING, savedRental.getStatus());
        assertEquals(PaymentStatus.PENDING, savedRental.getPaymentStatus());

        verify(availabilityValidationService).isCarAvailable(
                CAR_ID,
                request.getStartDate(),
                request.getEndDate()
        );

        verify(modelMapper).map(savedRental, RentalResponseDTO.class);

        verify(historyService).recordUserTransition(
                savedRental,
                null,
                RentalStatus.PENDING,
                renter,
                null,
                null,
                FIXED_DATE_TIME
        );
    }

    @Test
    void shouldTreatAdjacentDatesAsOneRentalDay() {
        User owner = User.builder()
                .id(OWNER_ID)
                .build();

        User renter = User.builder()
                .id(RENTER_ID)
                .build();

        Car car = createCar(owner, "80.00");

        RentalRequestDTO request = rentalRequest(
                FIXED_DATE.plusDays(2),
                FIXED_DATE.plusDays(3)
        );

        prepareRentalParticipants(car, renter);

        when(availabilityValidationService.isCarAvailable(
                CAR_ID,
                request.getStartDate(),
                request.getEndDate()
        )).thenReturn(true);

        prepareSuccessfulRentalPersistence(RentalResponseDTO.builder().build());

        rentalService.createRental(RENTER_ID, request);

        ArgumentCaptor<Rental> rentalCaptor = ArgumentCaptor.forClass(Rental.class);

        verify(rentalRepository).saveAndFlush(rentalCaptor.capture());

        Rental savedRental = rentalCaptor.getValue();

        assertEquals(1L, savedRental.getTotalDays());
        assertEquals(new BigDecimal("80.00"), savedRental.getTotalPrice());
    }

    @Test
    void shouldRejectRentalWhenRenterOwnsCar() {
        User renterAndOwner = User.builder()
                .id(RENTER_ID)
                .build();

        Car car = createCar(renterAndOwner, "50.00");

        RentalRequestDTO request = rentalRequest(
                FIXED_DATE.plusDays(2),
                FIXED_DATE.plusDays(5)
        );

        prepareRentalParticipants(car, renterAndOwner);

        SelfRentalNotAllowedException exception = assertThrows(
                SelfRentalNotAllowedException.class,
                () -> rentalService.createRental(RENTER_ID, request)
        );

        assertEquals("You cannot rent your own car", exception.getMessage());

        verifyNoInteractions(availabilityValidationService);
        verify(rentalRepository, never()).saveAndFlush(any(Rental.class));
        verifyNoInteractions(modelMapper);
    }

    @ParameterizedTest
    @MethodSource("invalidRentalDateRanges")
    void shouldRejectRentalWhenDateRangeIsInvalid(LocalDate startDate, LocalDate endDate) {
        User owner = User.builder()
                .id(OWNER_ID)
                .build();

        User renter = User.builder()
                .id(RENTER_ID)
                .build();

        Car car = createCar(owner, "50.00");

        RentalRequestDTO request = rentalRequest(startDate, endDate);

        prepareRentalParticipants(car, renter);

        InvalidRentalPeriodException exception = assertThrows(
                InvalidRentalPeriodException.class,
                () -> rentalService.createRental(RENTER_ID, request)
        );

        assertEquals("End date must be after start date", exception.getMessage());

        verifyNoInteractions(availabilityValidationService);
        verify(rentalRepository, never()).saveAndFlush(any(Rental.class));
        verifyNoInteractions(modelMapper);
    }

    @Test
    void shouldRejectRentalWhenCarIsUnavailable() {
        User owner = User.builder()
                .id(OWNER_ID)
                .build();

        User renter = User.builder()
                .id(RENTER_ID)
                .build();

        Car car = createCar(owner, "50.00");

        RentalRequestDTO request = rentalRequest(
                FIXED_DATE.plusDays(2),
                FIXED_DATE.plusDays(5)
        );

        prepareRentalParticipants(car, renter);

        when(availabilityValidationService.isCarAvailable(
                CAR_ID,
                request.getStartDate(),
                request.getEndDate()
        )).thenReturn(false);

        DateUnavailableException exception = assertThrows(
                DateUnavailableException.class,
                () -> rentalService.createRental(RENTER_ID, request)
        );

        assertEquals("Car is not available for the requested period", exception.getMessage());

        verify(rentalRepository, never()).saveAndFlush(any(Rental.class));
        verifyNoInteractions(modelMapper);
    }

    @Test
    void shouldReturnRentalsWhereUserIsRenter() {
        Rental firstRental = createRental(
                RentalStatus.COMPLETED,
                FIXED_DATE.minusDays(10),
                FIXED_DATE.minusDays(7)
        );
        firstRental.setId(101L);

        Rental secondRental = createRental(
                RentalStatus.APPROVED,
                FIXED_DATE.plusDays(2),
                FIXED_DATE.plusDays(5)
        );
        secondRental.setId(102L);

        RentalResponseDTO firstResponse = RentalResponseDTO.builder()
                .id(101L)
                .build();

        RentalResponseDTO secondResponse = RentalResponseDTO.builder()
                .id(102L)
                .build();

        Page<Rental> rentalPage = new PageImpl<>(
                List.of(firstRental, secondRental)
        );

        when(rentalRepository.findByRenterId(eq(RENTER_ID), any(Pageable.class)))
                .thenReturn(rentalPage);

        when(modelMapper.map(firstRental, RentalResponseDTO.class))
                .thenReturn(firstResponse);

        when(modelMapper.map(secondRental, RentalResponseDTO.class))
                .thenReturn(secondResponse);

        Page<RentalResponseDTO> responses = rentalService.getUserRentals(
                RENTER_ID,
                0,
                10
        );

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);

        assertAll(
                () -> assertEquals(2, responses.getTotalElements()),
                () -> assertSame(firstResponse, responses.getContent().get(0)),
                () -> assertSame(secondResponse, responses.getContent().get(1))
        );

        verify(userValidationService).verifyUserExists(RENTER_ID);
        verify(rentalRepository).findByRenterId(eq(RENTER_ID), pageableCaptor.capture());
        verify(modelMapper).map(firstRental, RentalResponseDTO.class);
        verify(modelMapper).map(secondRental, RentalResponseDTO.class);

        Pageable capturedPageable = pageableCaptor.getValue();

        Sort.Order createdAtOrder = capturedPageable.getSort()
                .getOrderFor("createdAt");

        Sort.Order idOrder = capturedPageable.getSort()
                .getOrderFor("id");

        assertNotNull(createdAtOrder);
        assertNotNull(idOrder);

        assertAll(
                () -> assertEquals(0, capturedPageable.getPageNumber()),
                () -> assertEquals(10, capturedPageable.getPageSize()),
                () -> assertEquals(Sort.Direction.DESC, createdAtOrder.getDirection()),
                () -> assertEquals(Sort.Direction.DESC, idOrder.getDirection())
        );
    }

    @Test
    void shouldReturnRentalsForCarsOwnedByUser() {
        Rental firstRental = createRental(
                RentalStatus.COMPLETED,
                FIXED_DATE.minusDays(10),
                FIXED_DATE.minusDays(7)
        );
        firstRental.setId(101L);

        Rental secondRental = createRental(
                RentalStatus.PENDING,
                FIXED_DATE.plusDays(3),
                FIXED_DATE.plusDays(6)
        );
        secondRental.setId(102L);

        RentalResponseDTO firstResponse = RentalResponseDTO.builder()
                .id(101L)
                .build();

        RentalResponseDTO secondResponse = RentalResponseDTO.builder()
                .id(102L)
                .build();

        Page<Rental> rentalPage = new PageImpl<>(
                List.of(firstRental, secondRental)
        );

        when(rentalRepository.findByCarOwnerId(eq(OWNER_ID), any(Pageable.class)))
                .thenReturn(rentalPage);

        when(modelMapper.map(firstRental, RentalResponseDTO.class))
                .thenReturn(firstResponse);

        when(modelMapper.map(secondRental, RentalResponseDTO.class))
                .thenReturn(secondResponse);

        Page<RentalResponseDTO> responses = rentalService.getOwnerRentals(
                OWNER_ID,
                1,
                5
        );

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);

        assertAll(
                () -> assertEquals(2, responses.getTotalElements()),
                () -> assertSame(firstResponse, responses.getContent().get(0)),
                () -> assertSame(secondResponse, responses.getContent().get(1))
        );

        verify(userValidationService).verifyUserExists(OWNER_ID);
        verify(rentalRepository).findByCarOwnerId(eq(OWNER_ID), pageableCaptor.capture());
        verify(modelMapper).map(firstRental, RentalResponseDTO.class);
        verify(modelMapper).map(secondRental, RentalResponseDTO.class);

        Pageable capturedPageable = pageableCaptor.getValue();

        Sort.Order createdAtOrder = capturedPageable.getSort()
                .getOrderFor("createdAt");

        Sort.Order idOrder = capturedPageable.getSort()
                .getOrderFor("id");

        assertNotNull(createdAtOrder);
        assertNotNull(idOrder);

        assertAll(
                () -> assertEquals(1, capturedPageable.getPageNumber()),
                () -> assertEquals(5, capturedPageable.getPageSize()),
                () -> assertEquals(Sort.Direction.DESC, createdAtOrder.getDirection()),
                () -> assertEquals(Sort.Direction.DESC, idOrder.getDirection())
        );
    }

    @ParameterizedTest
    @ValueSource(longs = {1L, 2L})
    void shouldAllowRentalParticipantToViewRental(long participantId) {
        Rental rental = createRental(
                RentalStatus.APPROVED,
                FIXED_DATE.plusDays(2),
                FIXED_DATE.plusDays(5)
        );

        RentalResponseDTO expectedResponse = RentalResponseDTO.builder()
                .id(RENTAL_ID)
                .build();

        when(rentalRepository.findById(RENTAL_ID))
                .thenReturn(Optional.of(rental));

        when(modelMapper.map(rental, RentalResponseDTO.class))
                .thenReturn(expectedResponse);

        RentalResponseDTO response = rentalService.getRentalById(
                participantId,
                RENTAL_ID
        );

        assertSame(expectedResponse, response);

        verify(userValidationService).verifyUserExists(participantId);
        verify(rentalRepository).findById(RENTAL_ID);
        verify(modelMapper).map(rental, RentalResponseDTO.class);
    }

    @Test
    void shouldRejectRentalViewByUnrelatedUser() {
        Rental rental = createRental(
                RentalStatus.APPROVED,
                FIXED_DATE.plusDays(2),
                FIXED_DATE.plusDays(5)
        );

        when(rentalRepository.findById(RENTAL_ID))
                .thenReturn(Optional.of(rental));

        UnauthorizedRentalAccessException exception = assertThrows(
                UnauthorizedRentalAccessException.class,
                () -> rentalService.getRentalById(UNRELATED_USER_ID, RENTAL_ID)
        );

        assertEquals("You are not authorized to view this rental", exception.getMessage());

        verify(userValidationService).verifyUserExists(UNRELATED_USER_ID);

        verify(rentalRepository).findById(RENTAL_ID);
        verifyNoInteractions(modelMapper);
    }

    @Test
    void shouldRejectRentalViewWhenRentalDoesNotExist() {
        when(rentalRepository.findById(RENTAL_ID))
                .thenReturn(Optional.empty());

        RentalNotFoundException exception = assertThrows(
                RentalNotFoundException.class,
                () -> rentalService.getRentalById(RENTER_ID, RENTAL_ID)
        );

        assertEquals("Rental not found", exception.getMessage());

        verify(userValidationService).verifyUserExists(RENTER_ID);
        verify(rentalRepository).findById(RENTAL_ID);
        verifyNoInteractions(modelMapper);
    }

    private static Stream<LocalDate> returnDatesAtOrBeforeCurrentDate() {
        return Stream.of(
                FIXED_DATE,
                FIXED_DATE.minusDays(1)
        );
    }

    private static Stream<Arguments> invalidRentalDateRanges() {
        return Stream.of(
                Arguments.of(
                        FIXED_DATE.plusDays(2),
                        FIXED_DATE.plusDays(2)
                ),
                Arguments.of(
                        FIXED_DATE.plusDays(3),
                        FIXED_DATE.plusDays(2)
                )
        );
    }

    private Car createCar(User owner, String dailyRate) {
        return Car.builder()
                .id(CAR_ID)
                .owner(owner)
                .dailyRate(new BigDecimal(dailyRate))
                .build();
    }

    private RentalRequestDTO rentalRequest(LocalDate startDate, LocalDate endDate) {
        return RentalRequestDTO.builder()
                .carId(CAR_ID)
                .startDate(startDate)
                .endDate(endDate)
                .build();
    }

    private void prepareRentalParticipants(Car car, User renter) {
        when(carValidationService.getActiveCarForUpdateOrThrow(CAR_ID))
                .thenReturn(car);

        when(userValidationService.getUserOrThrow(RENTER_ID))
                .thenReturn(renter);
    }

    private void prepareSuccessfulRentalPersistence(RentalResponseDTO expectedResponse) {
        when(rentalRepository.saveAndFlush(any(Rental.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(modelMapper.map(
                any(Rental.class),
                eq(RentalResponseDTO.class)
        )).thenReturn(expectedResponse);
    }

    private void prepareCarLockForApproval() {
        when(rentalRepository.findCarIdByRentalId(RENTAL_ID))
                .thenReturn(Optional.of(CAR_ID));
    }

    private void prepareCarLockForCancellation() {
        when(rentalRepository.findCarIdByRentalId(RENTAL_ID))
                .thenReturn(Optional.of(CAR_ID));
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
                .scheduledPickupAt(startDate.atTime(14, 0))
                .scheduledReturnAt(endDate.atTime(10, 0))
                .status(status)
                .build();
    }

    private RentalStatusUpdateDTO statusUpdateTo(RentalStatus newStatus) {
        RentalStatusUpdateDTO.RentalStatusUpdateDTOBuilder updateBuilder = RentalStatusUpdateDTO.builder()
                .status(newStatus);

        if (newStatus == RentalStatus.CANCELLED) {
            updateBuilder.cancellationReason(RentalCancellationReason.CHANGE_OF_PLANS);
        }

        return updateBuilder.build();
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
