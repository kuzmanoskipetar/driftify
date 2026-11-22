package com.driftify.service.imple;

import com.driftify.exception.InvalidOperationException;
import com.driftify.exception.ResourceNotFoundException;
import com.driftify.model.Payment;
import com.driftify.model.PaymentRefund;
import com.driftify.model.enumeration.PaymentCurrency;
import com.driftify.model.enumeration.PaymentProvider;
import com.driftify.model.enumeration.PaymentState;
import com.driftify.model.enumeration.RefundState;
import com.driftify.repository.PaymentRefundRepository;
import com.driftify.repository.PaymentRepository;
import com.driftify.service.payment.PaymentRefundRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentRefundMetadataPersistenceServiceTest {

    private static final Long PAYMENT_ID = 50L;

    private static final Long REFUND_ID = 75L;

    private static final String PROVIDER_PAYMENT_ID = "pi_driftify_123";

    private static final LocalDateTime CURRENT_TIME = LocalDateTime.of(2026, 11, 22, 12, 0);

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentRefundRepository paymentRefundRepository;

    private PaymentRefundMetadataPersistenceService paymentRefundMetadataPersistenceService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                CURRENT_TIME.toInstant(ZoneOffset.UTC),
                ZoneOffset.UTC
        );

        paymentRefundMetadataPersistenceService = new PaymentRefundMetadataPersistenceService(
                paymentRepository,
                paymentRefundRepository,
                clock
        );
    }

    @Test
    void shouldPrepareFullRefund() {
        Payment payment = createPayment();

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));

        when(paymentRefundRepository.calculateRefundAmountByStatuses(eq(PAYMENT_ID), any()))
                .thenReturn(BigDecimal.ZERO);

        when(paymentRefundRepository.saveAndFlush(any(PaymentRefund.class)))
                .thenAnswer(invocation -> {
                    PaymentRefund refund = invocation.getArgument(0);
                    refund.setId(REFUND_ID);

                    return refund;
                });

        PaymentRefundRequest request = paymentRefundMetadataPersistenceService.prepareRefund(PAYMENT_ID);

        assertAll(
                () -> assertEquals(REFUND_ID, request.refundId()),
                () -> assertEquals(PAYMENT_ID, request.paymentId()),
                () -> assertEquals(PROVIDER_PAYMENT_ID, request.providerPaymentId()),
                () -> assertEquals(new BigDecimal("120.00"), request.amount()),
                () -> assertEquals(PaymentCurrency.EUR, request.currency()),
                () -> assertEquals(PaymentState.REFUND_PENDING, payment.getStatus()),
                () -> assertEquals(CURRENT_TIME, payment.getStatusUpdatedAt())
        );

        ArgumentCaptor<PaymentRefund> refundCaptor = ArgumentCaptor.forClass(PaymentRefund.class);

        verify(paymentRefundRepository).saveAndFlush(refundCaptor.capture());

        PaymentRefund refund = refundCaptor.getValue();

        assertAll(
                () -> assertSame(payment, refund.getPayment()),
                () -> assertEquals(PaymentProvider.STRIPE, refund.getProvider()),
                () -> assertEquals(RefundState.REQUESTED, refund.getStatus()),
                () -> assertEquals(new BigDecimal("120.00"), refund.getAmount()),
                () -> assertEquals(PaymentCurrency.EUR, refund.getCurrency()),
                () -> assertEquals(CURRENT_TIME, refund.getStatusUpdatedAt()),
                () -> assertNull(refund.getProviderRefundId()),
                () -> assertNull(refund.getCompletedAt())
        );
    }

    @Test
    void shouldPrepareRemainingRefundAmount() {
        Payment payment = createPayment();
        payment.setStatus(PaymentState.PARTIALLY_REFUNDED);
        payment.setRefundedAmount(new BigDecimal("30.00"));

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));

        when(paymentRefundRepository.calculateRefundAmountByStatuses(eq(PAYMENT_ID), any()))
                .thenReturn(new BigDecimal("10.00"));

        when(paymentRefundRepository.saveAndFlush(any(PaymentRefund.class)))
                .thenAnswer(invocation -> {
                    PaymentRefund refund = invocation.getArgument(0);
                    refund.setId(REFUND_ID);

                    return refund;
                });

        PaymentRefundRequest request = paymentRefundMetadataPersistenceService.prepareRefund(PAYMENT_ID);

        assertEquals(
                new BigDecimal("80.00"),
                request.amount()
        );
    }

    @Test
    void shouldRejectRefundWhenPaymentDoesNotExist() {
        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> paymentRefundMetadataPersistenceService.prepareRefund(PAYMENT_ID)
        );

        assertEquals(
                "Payment not found",
                exception.getMessage()
        );

        verifyNoInteractions(paymentRefundRepository);
    }

    @Test
    void shouldRejectRefundWhenPaymentHasNotSucceeded() {
        Payment payment = createPayment();
        payment.setStatus(PaymentState.PROCESSING);

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> paymentRefundMetadataPersistenceService.prepareRefund(PAYMENT_ID)
        );

        assertEquals(
                "Only a successful payment can be refunded",
                exception.getMessage()
        );

        verifyNoInteractions(paymentRefundRepository);
    }

    @Test
    void shouldRejectRefundWithoutProviderReference() {
        Payment payment = createPayment();
        payment.setProviderPaymentId(null);

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> paymentRefundMetadataPersistenceService.prepareRefund(PAYMENT_ID)
        );

        assertEquals(
                "Payment is not linked to a payment provider",
                exception.getMessage()
        );

        verifyNoInteractions(paymentRefundRepository);
    }

    @Test
    void shouldRejectRefundWhenNoRefundableAmountRemains() {
        Payment payment = createPayment();
        payment.setRefundedAmount(new BigDecimal("100.00"));

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));

        when(paymentRefundRepository.calculateRefundAmountByStatuses(eq(PAYMENT_ID), any()))
                .thenReturn(new BigDecimal("20.00"));

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> paymentRefundMetadataPersistenceService.prepareRefund(PAYMENT_ID)
        );

        assertEquals(
                "Payment has no refundable amount remaining",
                exception.getMessage()
        );

        verify(paymentRefundRepository, never()).saveAndFlush(any(PaymentRefund.class));

        assertEquals(PaymentState.SUCCEEDED, payment.getStatus());
    }

    private Payment createPayment() {
        return Payment.builder()
                .id(PAYMENT_ID)
                .status(PaymentState.SUCCEEDED)
                .currency(PaymentCurrency.EUR)
                .provider(PaymentProvider.STRIPE)
                .providerPaymentId(PROVIDER_PAYMENT_ID)
                .grossAmount(new BigDecimal("120.00"))
                .refundedAmount(BigDecimal.ZERO)
                .build();
    }
}
