package com.driftify.payment.service.impl;

import com.driftify.exception.ResourceNotFoundException;
import com.driftify.car.listing.model.Car;
import com.driftify.payment.model.Payment;
import com.driftify.rental.model.Rental;
import com.driftify.payment.model.enumeration.PaymentProvider;
import com.driftify.payment.model.enumeration.PaymentState;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.payment.repository.PaymentRepository;
import com.driftify.rental.repository.RentalRepository;
import com.driftify.rental.service.impl.RentalStatusHistoryService;
import com.driftify.car.availability.service.CarAvailabilityService;
import com.driftify.car.listing.service.CarValidationService;
import com.driftify.payment.service.PaymentExpirationCandidate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentExpirationPersistenceServiceTest {

    private static final Long PAYMENT_ID = 50L;

    private static final Long RENTAL_ID = 100L;

    private static final Long CAR_ID = 150L;

    private static final String PROVIDER_PAYMENT_ID = "pi_driftify_123";

    private static final LocalDateTime CURRENT_TIME = LocalDateTime.of(2026, 11, 20, 12, 0);

    private static final LocalDateTime ORIGINAL_STATUS_UPDATED_AT = CURRENT_TIME.minusHours(24);

    private static final LocalDate START_DATE = LocalDate.of(2026, 12, 10);

    private static final LocalDate END_DATE = LocalDate.of(2026, 12, 15);

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private RentalRepository rentalRepository;

    @Mock
    private CarValidationService carValidationService;

    @Mock
    private CarAvailabilityService carAvailabilityService;

    @Mock
    private RentalStatusHistoryService historyService;

    private PaymentExpirationPersistenceService paymentExpirationPersistenceService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                CURRENT_TIME.toInstant(ZoneOffset.UTC),
                ZoneOffset.UTC
        );

        paymentExpirationPersistenceService = new PaymentExpirationPersistenceService(
                paymentRepository,
                rentalRepository,
                carValidationService,
                carAvailabilityService,
                historyService,
                clock
        );
    }

    @Test
    void shouldExpireEligiblePaymentAndRentalAndReleaseDates() {
        Car car = createCar(CAR_ID);
        Rental rental = createRental(car);
        Payment payment = createPayment(rental);
        PaymentExpirationCandidate candidate = createCandidate();

        prepareLockedEntities(car, rental, payment);

        boolean expired = paymentExpirationPersistenceService.expireIfStillEligible(candidate);

        assertAll(
                () -> assertTrue(expired),
                () -> assertEquals(PaymentState.CANCELLED, payment.getStatus()),
                () -> assertEquals(CURRENT_TIME, payment.getStatusUpdatedAt()),
                () -> assertEquals(CURRENT_TIME, payment.getCancelledAt()),
                () -> assertEquals(RentalStatus.EXPIRED, rental.getStatus()),
                () -> assertEquals(CURRENT_TIME, rental.getStatusUpdatedAt())
        );

        InOrder lockOrder = inOrder(
                carValidationService,
                rentalRepository,
                paymentRepository
        );

        lockOrder.verify(carValidationService).getCarForUpdateOrThrow(CAR_ID);
        lockOrder.verify(rentalRepository).findByIdForStatusUpdate(RENTAL_ID);
        lockOrder.verify(paymentRepository).findByIdForUpdate(PAYMENT_ID);

        verify(carAvailabilityService).unblockCarDatesInternal(CAR_ID, START_DATE, END_DATE);
        verify(historyService).recordSystemTransition(
                rental,
                RentalStatus.APPROVED,
                RentalStatus.EXPIRED,
                CURRENT_TIME
        );
        verify(paymentRepository, never()).save(any(Payment.class));
        verify(rentalRepository, never()).save(any(Rental.class));
    }

    @Test
    void shouldExpirePaymentAtExactDeadline() {
        Car car = createCar(CAR_ID);
        Rental rental = createRental(car);
        Payment payment = createPayment(rental);
        payment.setPaymentDueAt(CURRENT_TIME);

        prepareLockedEntities(car, rental, payment);

        boolean expired = paymentExpirationPersistenceService.expireIfStillEligible(createCandidate());

        assertTrue(expired);
    }

    @Test
    void shouldExpirePaymentWithoutProviderReference() {
        Car car = createCar(CAR_ID);
        Rental rental = createRental(car);
        Payment payment = createPayment(rental);
        payment.setProvider(null);
        payment.setProviderPaymentId(null);

        PaymentExpirationCandidate candidate = createCandidate(null, null);

        prepareLockedEntities(car, rental, payment);

        boolean expired = paymentExpirationPersistenceService.expireIfStillEligible(candidate);

        assertTrue(expired);
        verify(carAvailabilityService).unblockCarDatesInternal(CAR_ID, START_DATE, END_DATE);
    }

    @Test
    void shouldCompleteRentalExpirationWhenWebhookAlreadyCancelledPayment() {
        Payment payment = prepareEligibleEntities();
        LocalDateTime providerCancelledAt = CURRENT_TIME.minusSeconds(30);
        payment.setStatus(PaymentState.CANCELLED);
        payment.setStatusUpdatedAt(providerCancelledAt);
        payment.setCancelledAt(providerCancelledAt);

        boolean expired = paymentExpirationPersistenceService.expireIfStillEligible(createCandidate());

        assertAll(
                () -> assertTrue(expired),
                () -> assertEquals(PaymentState.CANCELLED, payment.getStatus()),
                () -> assertEquals(providerCancelledAt, payment.getStatusUpdatedAt()),
                () -> assertEquals(providerCancelledAt, payment.getCancelledAt()),
                () -> assertEquals(RentalStatus.EXPIRED, payment.getRental().getStatus()),
                () -> assertEquals(CURRENT_TIME, payment.getRental().getStatusUpdatedAt())
        );

        verify(carAvailabilityService).unblockCarDatesInternal(CAR_ID, START_DATE, END_DATE);
    }

    @Test
    void shouldNotRepeatAlreadyCompletedExpirationEffects() {
        Payment payment = prepareEligibleEntities();
        PaymentExpirationCandidate candidate = createCandidate();

        boolean firstExpiration = paymentExpirationPersistenceService.expireIfStillEligible(candidate);
        boolean repeatedExpiration = paymentExpirationPersistenceService.expireIfStillEligible(candidate);

        assertAll(
                () -> assertTrue(firstExpiration),
                () -> assertFalse(repeatedExpiration),
                () -> assertEquals(PaymentState.CANCELLED, payment.getStatus()),
                () -> assertEquals(RentalStatus.EXPIRED, payment.getRental().getStatus())
        );

        verify(historyService, times(1)).recordSystemTransition(
                payment.getRental(),
                RentalStatus.APPROVED,
                RentalStatus.EXPIRED,
                CURRENT_TIME
        );
        verify(carAvailabilityService, times(1)).unblockCarDatesInternal(CAR_ID, START_DATE, END_DATE);
    }

    @Test
    void shouldThrowWhenRentalDoesNotExist() {
        Car car = createCar(CAR_ID);

        when(carValidationService.getCarForUpdateOrThrow(CAR_ID))
                .thenReturn(car);
        when(rentalRepository.findByIdForStatusUpdate(RENTAL_ID))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> paymentExpirationPersistenceService.expireIfStillEligible(createCandidate())
        );

        assertEquals(
                "Rental not found for payment expiration",
                exception.getMessage()
        );

        verify(paymentRepository, never()).findByIdForUpdate(anyLong());
        verifyNoInteractions(carAvailabilityService);
    }

    @Test
    void shouldThrowWhenPaymentDoesNotExist() {
        Car car = createCar(CAR_ID);
        Rental rental = createRental(car);

        when(carValidationService.getCarForUpdateOrThrow(CAR_ID))
                .thenReturn(car);
        when(rentalRepository.findByIdForStatusUpdate(RENTAL_ID))
                .thenReturn(Optional.of(rental));
        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> paymentExpirationPersistenceService.expireIfStillEligible(createCandidate())
        );

        assertEquals(
                "Payment not found for expiration",
                exception.getMessage()
        );

        verifyNoInteractions(carAvailabilityService);
    }

    @Test
    void shouldNotExpirePaymentThatIsNoLongerAwaitingPayment() {
        Payment payment = prepareEligibleEntities();
        payment.setStatus(PaymentState.SUCCEEDED);

        boolean expired = paymentExpirationPersistenceService.expireIfStillEligible(createCandidate());

        assertFalse(expired);
        verifyNoInteractions(carAvailabilityService);
    }

    @Test
    void shouldNotExpireRentalThatIsNoLongerApproved() {
        Payment payment = prepareEligibleEntities();
        payment.getRental().setStatus(RentalStatus.CANCELLED);

        boolean expired = paymentExpirationPersistenceService.expireIfStillEligible(createCandidate());

        assertFalse(expired);
        verifyNoInteractions(carAvailabilityService);
    }

    @Test
    void shouldNotExpirePaymentBeforeDeadline() {
        Payment payment = prepareEligibleEntities();
        payment.setPaymentDueAt(CURRENT_TIME.plusMinutes(1));

        boolean expired = paymentExpirationPersistenceService.expireIfStillEligible(createCandidate());

        assertFalse(expired);
        verifyNoInteractions(carAvailabilityService);
    }

    @Test
    void shouldNotExpirePaymentWhenProviderReferenceChanged() {
        Payment payment = prepareEligibleEntities();
        payment.setProviderPaymentId("pi_driftify_changed");

        boolean expired = paymentExpirationPersistenceService.expireIfStillEligible(createCandidate());

        assertFalse(expired);
        verifyNoInteractions(carAvailabilityService);
    }

    @Test
    void shouldNotExpirePaymentFromAnotherRental() {
        Payment payment = prepareEligibleEntities();
        payment.getRental().setId(999L);

        boolean expired = paymentExpirationPersistenceService.expireIfStillEligible(createCandidate());

        assertFalse(expired);
        verifyNoInteractions(carAvailabilityService);
    }

    @Test
    void shouldNotExpireRentalFromAnotherCar() {
        Payment payment = prepareEligibleEntities();
        payment.getRental().setCar(createCar(999L));

        boolean expired = paymentExpirationPersistenceService.expireIfStillEligible(createCandidate());

        assertFalse(expired);
        verifyNoInteractions(carAvailabilityService);
    }

    private Payment prepareEligibleEntities() {
        Car car = createCar(CAR_ID);
        Rental rental = createRental(car);
        Payment payment = createPayment(rental);

        prepareLockedEntities(car, rental, payment);

        return payment;
    }

    private void prepareLockedEntities(Car car, Rental rental, Payment payment) {
        when(carValidationService.getCarForUpdateOrThrow(CAR_ID))
                .thenReturn(car);
        when(rentalRepository.findByIdForStatusUpdate(RENTAL_ID))
                .thenReturn(Optional.of(rental));
        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));
    }

    private PaymentExpirationCandidate createCandidate() {
        return createCandidate(PaymentProvider.STRIPE, PROVIDER_PAYMENT_ID);
    }

    private PaymentExpirationCandidate createCandidate(
            PaymentProvider provider,
            String providerPaymentId
    ) {
        return new PaymentExpirationCandidate(
                PAYMENT_ID,
                RENTAL_ID,
                CAR_ID,
                provider,
                providerPaymentId
        );
    }

    private Car createCar(Long carId) {
        return Car.builder()
                .id(carId)
                .build();
    }

    private Rental createRental(Car car) {
        return Rental.builder()
                .id(RENTAL_ID)
                .car(car)
                .status(RentalStatus.APPROVED)
                .startDate(START_DATE)
                .endDate(END_DATE)
                .statusUpdatedAt(ORIGINAL_STATUS_UPDATED_AT)
                .build();
    }

    private Payment createPayment(Rental rental) {
        return Payment.builder()
                .id(PAYMENT_ID)
                .rental(rental)
                .status(PaymentState.REQUIRES_PAYMENT)
                .provider(PaymentProvider.STRIPE)
                .providerPaymentId(PROVIDER_PAYMENT_ID)
                .paymentDueAt(CURRENT_TIME.minusMinutes(1))
                .statusUpdatedAt(ORIGINAL_STATUS_UPDATED_AT)
                .build();
    }
}
