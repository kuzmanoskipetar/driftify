package com.driftify.payment.service.impl;

import com.driftify.payment.config.PaymentProperties;
import com.driftify.exception.DuplicateResourceException;
import com.driftify.exception.InvalidOperationException;
import com.driftify.payment.model.Payment;
import com.driftify.rental.model.Rental;
import com.driftify.payment.model.enumeration.PaymentCurrency;
import com.driftify.payment.model.enumeration.PaymentProvider;
import com.driftify.payment.model.enumeration.PaymentState;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.payment.repository.PaymentRepository;
import com.driftify.payment.service.event.PaymentRefundRequestedEvent;
import com.driftify.payment.service.event.PaymentCancellationRequestedEvent;
import com.driftify.payment.service.PaymentCancellationCandidate;
import com.driftify.payment.gateway.PaymentRefundRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {

    private static final Long RENTAL_ID = 100L;

    private static final LocalDateTime APPROVED_AT = LocalDateTime.of(2026, 10, 16, 10, 30);

    private static final LocalDateTime CANCELLED_AT = LocalDateTime.of(2026, 10, 17, 8, 15);

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentRefundMetadataPersistenceService paymentRefundMetadataPersistenceService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private PaymentServiceImpl paymentService;

    @BeforeEach
    void setUp() {
        PaymentProperties paymentProperties = new PaymentProperties(
                new BigDecimal("0.10"),
                Duration.ofHours(24),
                PaymentCurrency.EUR
        );

        paymentService = new PaymentServiceImpl(
                paymentRepository,
                paymentProperties,
                paymentRefundMetadataPersistenceService,
                eventPublisher
        );
    }

    @Test
    void shouldCreatePaymentForApprovedRental() {
        Rental rental = createRental(
                RentalStatus.APPROVED,
                APPROVED_AT,
                new BigDecimal("99.99")
        );

        when(paymentRepository.existsByRentalId(RENTAL_ID))
                .thenReturn(false);

        paymentService.createPaymentForApprovedRental(rental);

        ArgumentCaptor<Payment> paymentCaptor = ArgumentCaptor.forClass(Payment.class);

        verify(paymentRepository).save(paymentCaptor.capture());

        Payment savedPayment = paymentCaptor.getValue();

        assertAll(
                () -> assertSame(rental, savedPayment.getRental()),
                () -> assertEquals(PaymentState.REQUIRES_PAYMENT, savedPayment.getStatus()),
                () -> assertEquals(PaymentCurrency.EUR, savedPayment.getCurrency()),
                () -> assertEquals(new BigDecimal("99.99"), savedPayment.getGrossAmount()),
                () -> assertEquals(new BigDecimal("10.00"), savedPayment.getPlatformFeeAmount()),
                () -> assertEquals(new BigDecimal("89.99"), savedPayment.getOwnerAmount()),
                () -> assertEquals(APPROVED_AT.plusHours(24), savedPayment.getPaymentDueAt()),
                () -> assertEquals(APPROVED_AT, savedPayment.getStatusUpdatedAt())
        );
    }

    @Test
    void shouldRejectPaymentCreationForRentalThatIsNotApproved() {
        Rental rental = createRental(
                RentalStatus.PENDING,
                APPROVED_AT,
                new BigDecimal("100.00")
        );

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> paymentService.createPaymentForApprovedRental(rental)
        );

        assertEquals(
                "Payment can only be created for an approved rental",
                exception.getMessage()
        );

        verifyNoInteractions(paymentRepository);
    }

    @Test
    void shouldRejectPaymentCreationWithoutApprovalTimestamp() {
        Rental rental = createRental(
                RentalStatus.APPROVED,
                null,
                new BigDecimal("100.00")
        );

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> paymentService.createPaymentForApprovedRental(rental)
        );

        assertEquals(
                "Approved rental must have an approval timestamp",
                exception.getMessage()
        );

        verifyNoInteractions(paymentRepository);
    }

    @Test
    void shouldRejectDuplicatePaymentForRental() {
        Rental rental = createRental(
                RentalStatus.APPROVED,
                APPROVED_AT,
                new BigDecimal("100.00")
        );

        when(paymentRepository.existsByRentalId(RENTAL_ID))
                .thenReturn(true);

        DuplicateResourceException exception = assertThrows(
                DuplicateResourceException.class,
                () -> paymentService.createPaymentForApprovedRental(rental)
        );

        assertEquals(
                "Payment already exists for this rental",
                exception.getMessage()
        );

        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void shouldVerifyRentalIsPaidWhenPaymentSucceeded() {
        when(paymentRepository.existsByRentalIdAndStatus(
                RENTAL_ID,
                PaymentState.SUCCEEDED
        )).thenReturn(true);

        paymentService.verifyRentalIsPaid(RENTAL_ID);

        verify(paymentRepository).existsByRentalIdAndStatus(
                RENTAL_ID,
                PaymentState.SUCCEEDED
        );
    }

    @Test
    void shouldRejectRentalAsUnpaidWithoutSuccessfulPayment() {
        when(paymentRepository.existsByRentalIdAndStatus(
                RENTAL_ID,
                PaymentState.SUCCEEDED
        )).thenReturn(false);

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> paymentService.verifyRentalIsPaid(RENTAL_ID)
        );

        assertEquals(
                "The rental cannot be picked up until payment is completed",
                exception.getMessage()
        );
    }

    @Test
    void shouldCancelPaymentAwaitingPayment() {
        Payment payment = createPayment(PaymentState.REQUIRES_PAYMENT);

        when(paymentRepository.findByRentalIdForUpdate(RENTAL_ID))
                .thenReturn(Optional.of(payment));

        paymentService.handlePaymentForRentalCancellation(
                RENTAL_ID,
                CANCELLED_AT
        );

        assertAll(
                () -> assertEquals(PaymentState.CANCELLED, payment.getStatus()),
                () -> assertEquals(CANCELLED_AT, payment.getStatusUpdatedAt()),
                () -> assertEquals(CANCELLED_AT, payment.getCancelledAt())
        );

        verify(paymentRepository).findByRentalIdForUpdate(RENTAL_ID);
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void shouldRequestProviderCancellationAfterCancellingInitializedPayment() {
        Payment payment = createPayment(PaymentState.REQUIRES_PAYMENT);
        payment.setProvider(PaymentProvider.STRIPE);
        payment.setProviderPaymentId("pi_cancel_test");

        when(paymentRepository.findByRentalIdForUpdate(RENTAL_ID))
                .thenReturn(Optional.of(payment));

        paymentService.handlePaymentForRentalCancellation(RENTAL_ID, CANCELLED_AT);

        verify(eventPublisher).publishEvent(new PaymentCancellationRequestedEvent(
                new PaymentCancellationCandidate(
                        payment.getId(),
                        PaymentProvider.STRIPE,
                        "pi_cancel_test"
                )
        ));
    }

    @Test
    void shouldIgnoreCancellationWhenRentalHasNoPayment() {
        when(paymentRepository.findByRentalIdForUpdate(RENTAL_ID))
                .thenReturn(Optional.empty());

        paymentService.handlePaymentForRentalCancellation(
                RENTAL_ID,
                CANCELLED_AT
        );

        verify(paymentRepository).findByRentalIdForUpdate(RENTAL_ID);
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void shouldTreatAlreadyCancelledPaymentAsIdempotent() {
        LocalDateTime originalCancellationTime =
                CANCELLED_AT.minusHours(1);

        Payment payment = createPayment(PaymentState.CANCELLED);
        payment.setStatusUpdatedAt(originalCancellationTime);
        payment.setCancelledAt(originalCancellationTime);

        when(paymentRepository.findByRentalIdForUpdate(RENTAL_ID))
                .thenReturn(Optional.of(payment));

        paymentService.handlePaymentForRentalCancellation(
                RENTAL_ID,
                CANCELLED_AT
        );

        assertAll(
                () -> assertEquals(PaymentState.CANCELLED, payment.getStatus()),
                () -> assertEquals(originalCancellationTime, payment.getStatusUpdatedAt()),
                () -> assertEquals(originalCancellationTime, payment.getCancelledAt())
        );
    }

    @ParameterizedTest
    @EnumSource(value = PaymentState.class, names = {"SUCCEEDED", "PARTIALLY_REFUNDED"})
    void shouldPrepareRefundForPaidRentalCancellation(PaymentState paymentState) {
        Payment payment = createPayment(paymentState);
        PaymentRefundRequest request = mock(PaymentRefundRequest.class);

        when(paymentRepository.findByRentalIdForUpdate(RENTAL_ID))
                .thenReturn(Optional.of(payment));
        when(paymentRefundMetadataPersistenceService.prepareRefund(payment.getId()))
                .thenReturn(request);

        paymentService.handlePaymentForRentalCancellation(
                RENTAL_ID,
                CANCELLED_AT
        );

        verify(paymentRefundMetadataPersistenceService).prepareRefund(payment.getId());
        verify(eventPublisher).publishEvent(new PaymentRefundRequestedEvent(request));
    }

    @ParameterizedTest
    @EnumSource(value = PaymentState.class, names = {"REFUND_PENDING", "REFUNDED"})
    void shouldNotCreateAnotherRefundWhenRefundIsAlreadyPendingOrCompleted(PaymentState paymentState) {
        Payment payment = createPayment(paymentState);

        when(paymentRepository.findByRentalIdForUpdate(RENTAL_ID))
                .thenReturn(Optional.of(payment));

        paymentService.handlePaymentForRentalCancellation(
                RENTAL_ID,
                CANCELLED_AT
        );

        verifyNoInteractions(paymentRefundMetadataPersistenceService, eventPublisher);
    }

    @Test
    void shouldRejectCancellationWhilePaymentIsProcessing() {
        Payment payment = createPayment(PaymentState.PROCESSING);

        when(paymentRepository.findByRentalIdForUpdate(RENTAL_ID))
                .thenReturn(Optional.of(payment));

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> paymentService.handlePaymentForRentalCancellation(
                        RENTAL_ID,
                        CANCELLED_AT
                )
        );

        assertEquals(
                "Payment cannot be safely cancelled in its current state",
                exception.getMessage()
        );

        assertAll(
                () -> assertEquals(PaymentState.PROCESSING, payment.getStatus()),
                () -> assertNull(payment.getCancelledAt())
        );

        verifyNoInteractions(paymentRefundMetadataPersistenceService, eventPublisher);
    }

    private Rental createRental(
            RentalStatus status,
            LocalDateTime statusUpdatedAt,
            BigDecimal totalPrice
    ) {
        return Rental.builder()
                .id(RENTAL_ID)
                .status(status)
                .statusUpdatedAt(statusUpdatedAt)
                .totalPrice(totalPrice)
                .build();
    }

    private Payment createPayment(PaymentState status) {
        return Payment.builder()
                .id(50L)
                .status(status)
                .build();
    }
}
