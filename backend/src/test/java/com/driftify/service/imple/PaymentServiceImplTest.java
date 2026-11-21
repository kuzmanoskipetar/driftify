package com.driftify.service.imple;

import com.driftify.config.PaymentProperties;
import com.driftify.exception.DuplicateResourceException;
import com.driftify.exception.InvalidOperationException;
import com.driftify.model.Payment;
import com.driftify.model.Rental;
import com.driftify.model.enumeration.PaymentCurrency;
import com.driftify.model.enumeration.PaymentState;
import com.driftify.model.enumeration.RentalStatus;
import com.driftify.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
                paymentProperties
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

        when(paymentRepository.findByRentalId(RENTAL_ID))
                .thenReturn(Optional.of(payment));

        paymentService.cancelUnpaidPaymentForRental(
                RENTAL_ID,
                CANCELLED_AT
        );

        assertAll(
                () -> assertEquals(PaymentState.CANCELLED, payment.getStatus()),
                () -> assertEquals(CANCELLED_AT, payment.getStatusUpdatedAt()),
                () -> assertEquals(CANCELLED_AT, payment.getCancelledAt())
        );

        verify(paymentRepository).findByRentalId(RENTAL_ID);
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void shouldIgnoreCancellationWhenRentalHasNoPayment() {
        when(paymentRepository.findByRentalId(RENTAL_ID))
                .thenReturn(Optional.empty());

        paymentService.cancelUnpaidPaymentForRental(
                RENTAL_ID,
                CANCELLED_AT
        );

        verify(paymentRepository).findByRentalId(RENTAL_ID);
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void shouldTreatAlreadyCancelledPaymentAsIdempotent() {
        LocalDateTime originalCancellationTime =
                CANCELLED_AT.minusHours(1);

        Payment payment = createPayment(PaymentState.CANCELLED);
        payment.setStatusUpdatedAt(originalCancellationTime);
        payment.setCancelledAt(originalCancellationTime);

        when(paymentRepository.findByRentalId(RENTAL_ID))
                .thenReturn(Optional.of(payment));

        paymentService.cancelUnpaidPaymentForRental(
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
    @EnumSource(
            value = PaymentState.class,
            names = {
                    "PROCESSING",
                    "SUCCEEDED",
                    "REFUND_PENDING",
                    "PARTIALLY_REFUNDED",
                    "REFUNDED"
            }
    )
    void shouldRejectCancellationWhenPaymentRequiresRefundHandling(
            PaymentState paymentState
    ) {
        Payment payment = createPayment(paymentState);

        when(paymentRepository.findByRentalId(RENTAL_ID))
                .thenReturn(Optional.of(payment));

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> paymentService.cancelUnpaidPaymentForRental(
                        RENTAL_ID,
                        CANCELLED_AT
                )
        );

        assertEquals(
                "Only a payment awaiting payment can be cancelled without a refund",
                exception.getMessage()
        );

        assertAll(
                () -> assertEquals(paymentState, payment.getStatus()),
                () -> assertNull(payment.getCancelledAt())
        );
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
                .status(status)
                .build();
    }
}
