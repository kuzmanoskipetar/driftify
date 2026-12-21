package com.driftify.payment.service.impl;

import com.driftify.exception.InvalidOperationException;
import com.driftify.exception.ResourceNotFoundException;
import com.driftify.payment.model.Payment;
import com.driftify.payment.model.PaymentRefund;
import com.driftify.payment.model.enumeration.PaymentCurrency;
import com.driftify.payment.model.enumeration.PaymentProvider;
import com.driftify.payment.model.enumeration.PaymentState;
import com.driftify.payment.model.enumeration.RefundState;
import com.driftify.payment.repository.PaymentRefundRepository;
import com.driftify.payment.repository.PaymentRepository;
import com.driftify.payment.gateway.PaymentRefundRequest;
import com.driftify.payment.service.PaymentRefundReconciliationCandidate;
import com.driftify.payment.gateway.ProviderRefundSnapshot;
import com.driftify.payment.gateway.ProviderRefundStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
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

    private static final String PROVIDER_REFUND_ID = "re_driftify_123";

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

    @Test
    void shouldPrepareRequestedRefundForRetry() {
        Payment payment = createPaymentAwaitingRefund();
        PaymentRefund refund = createRequestedRefund(payment, new BigDecimal("120.00"));

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));
        when(paymentRefundRepository.findByIdForUpdate(REFUND_ID))
                .thenReturn(Optional.of(refund));

        PaymentRefundRequest request = paymentRefundMetadataPersistenceService.prepareRefundRetry(PAYMENT_ID, REFUND_ID);

        assertAll(
                () -> assertEquals(REFUND_ID, request.refundId()),
                () -> assertEquals(PAYMENT_ID, request.paymentId()),
                () -> assertEquals(PROVIDER_PAYMENT_ID, request.providerPaymentId()),
                () -> assertEquals(new BigDecimal("120.00"), request.amount()),
                () -> assertEquals(PaymentCurrency.EUR, request.currency())
        );

        InOrder lockOrder = inOrder(paymentRepository, paymentRefundRepository);

        lockOrder.verify(paymentRepository).findByIdForUpdate(PAYMENT_ID);
        lockOrder.verify(paymentRefundRepository).findByIdForUpdate(REFUND_ID);
    }

    @Test
    void shouldRejectRetryWhenRefundIsNoLongerRequested() {
        Payment payment = createPaymentAwaitingRefund();
        PaymentRefund refund = createRequestedRefund(payment, new BigDecimal("120.00"));
        refund.setProviderRefundId(PROVIDER_REFUND_ID);
        refund.setStatus(RefundState.PENDING);

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));
        when(paymentRefundRepository.findByIdForUpdate(REFUND_ID))
                .thenReturn(Optional.of(refund));

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> paymentRefundMetadataPersistenceService.prepareRefundRetry(PAYMENT_ID, REFUND_ID)
        );

        assertEquals(
                "Only a requested payment refund can be retried",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectRetryWhenRefundDoesNotExist() {
        Payment payment = createPaymentAwaitingRefund();

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));
        when(paymentRefundRepository.findByIdForUpdate(REFUND_ID))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> paymentRefundMetadataPersistenceService.prepareRefundRetry(PAYMENT_ID, REFUND_ID)
        );

        assertEquals(
                "Payment refund not found",
                exception.getMessage()
        );

        verify(paymentRepository).findByIdForUpdate(PAYMENT_ID);
        verify(paymentRefundRepository).findByIdForUpdate(REFUND_ID);
    }

    @Test
    void shouldSavePendingProviderRefundResult() {
        Payment payment = createPaymentAwaitingRefund();
        PaymentRefund refund = createRequestedRefund(payment, new BigDecimal("120.00"));
        PaymentRefundRequest request = createRefundRequest(new BigDecimal("120.00"));
        ProviderRefundSnapshot snapshot = createProviderSnapshot(
                ProviderRefundStatus.PENDING,
                12_000L
        );

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));
        when(paymentRefundRepository.findByIdForUpdate(REFUND_ID))
                .thenReturn(Optional.of(refund));

        paymentRefundMetadataPersistenceService.saveProviderResult(request, snapshot);

        assertAll(
                () -> assertEquals(PROVIDER_REFUND_ID, refund.getProviderRefundId()),
                () -> assertEquals(RefundState.PENDING, refund.getStatus()),
                () -> assertEquals(CURRENT_TIME, refund.getStatusUpdatedAt()),
                () -> assertNull(refund.getCompletedAt()),
                () -> assertEquals(PaymentState.REFUND_PENDING, payment.getStatus()),
                () -> assertEquals(BigDecimal.ZERO, payment.getRefundedAmount())
        );

        InOrder lockOrder = inOrder(paymentRepository, paymentRefundRepository);

        lockOrder.verify(paymentRepository).findByIdForUpdate(PAYMENT_ID);
        lockOrder.verify(paymentRefundRepository).findByIdForUpdate(REFUND_ID);
    }

    @Test
    void shouldApplySuccessfulFullRefund() {
        Payment payment = createPaymentAwaitingRefund();
        PaymentRefund refund = createRequestedRefund(payment, new BigDecimal("120.00"));

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));
        when(paymentRefundRepository.findByIdForUpdate(REFUND_ID))
                .thenReturn(Optional.of(refund));

        paymentRefundMetadataPersistenceService.saveProviderResult(
                createRefundRequest(new BigDecimal("120.00")),
                createProviderSnapshot(ProviderRefundStatus.SUCCEEDED, 12_000L)
        );

        assertAll(
                () -> assertEquals(RefundState.SUCCEEDED, refund.getStatus()),
                () -> assertEquals(CURRENT_TIME, refund.getCompletedAt()),
                () -> assertEquals(PaymentState.REFUNDED, payment.getStatus()),
                () -> assertEquals(new BigDecimal("120.00"), payment.getRefundedAmount()),
                () -> assertEquals(CURRENT_TIME, payment.getRefundedAt()),
                () -> assertEquals(CURRENT_TIME, payment.getStatusUpdatedAt())
        );
    }

    @Test
    void shouldRestoreSuccessfulPaymentWhenRefundFails() {
        Payment payment = createPaymentAwaitingRefund();
        PaymentRefund refund = createRequestedRefund(payment, new BigDecimal("120.00"));

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));
        when(paymentRefundRepository.findByIdForUpdate(REFUND_ID))
                .thenReturn(Optional.of(refund));

        paymentRefundMetadataPersistenceService.saveProviderResult(
                createRefundRequest(new BigDecimal("120.00")),
                createProviderSnapshot(ProviderRefundStatus.FAILED, 12_000L)
        );

        assertAll(
                () -> assertEquals(RefundState.FAILED, refund.getStatus()),
                () -> assertEquals(CURRENT_TIME, refund.getCompletedAt()),
                () -> assertEquals(PaymentState.SUCCEEDED, payment.getStatus()),
                () -> assertEquals(BigDecimal.ZERO, payment.getRefundedAmount()),
                () -> assertNull(payment.getRefundedAt())
        );
    }

    @Test
    void shouldTreatRepeatedSuccessfulResultAsIdempotent() {
        LocalDateTime originalCompletionTime = CURRENT_TIME.minusMinutes(10);

        Payment payment = createPayment();
        payment.setStatus(PaymentState.REFUNDED);
        payment.setRefundedAmount(new BigDecimal("120.00"));
        payment.setRefundedAt(originalCompletionTime);
        payment.setStatusUpdatedAt(originalCompletionTime);

        PaymentRefund refund = createRequestedRefund(payment, new BigDecimal("120.00"));
        refund.setProviderRefundId(PROVIDER_REFUND_ID);
        refund.setStatus(RefundState.SUCCEEDED);
        refund.setStatusUpdatedAt(originalCompletionTime);
        refund.setCompletedAt(originalCompletionTime);

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));
        when(paymentRefundRepository.findByIdForUpdate(REFUND_ID))
                .thenReturn(Optional.of(refund));

        paymentRefundMetadataPersistenceService.saveProviderResult(
                createRefundRequest(new BigDecimal("120.00")),
                createProviderSnapshot(ProviderRefundStatus.SUCCEEDED, 12_000L)
        );

        assertAll(
                () -> assertEquals(new BigDecimal("120.00"), payment.getRefundedAmount()),
                () -> assertEquals(originalCompletionTime, payment.getRefundedAt()),
                () -> assertEquals(originalCompletionTime, payment.getStatusUpdatedAt()),
                () -> assertEquals(originalCompletionTime, refund.getCompletedAt()),
                () -> assertEquals(originalCompletionTime, refund.getStatusUpdatedAt())
        );
    }

    @Test
    void shouldRejectUnexpectedProviderRefundAmount() {
        Payment payment = createPaymentAwaitingRefund();
        PaymentRefund refund = createRequestedRefund(payment, new BigDecimal("120.00"));

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));
        when(paymentRefundRepository.findByIdForUpdate(REFUND_ID))
                .thenReturn(Optional.of(refund));

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> paymentRefundMetadataPersistenceService.saveProviderResult(
                        createRefundRequest(new BigDecimal("120.00")),
                        createProviderSnapshot(ProviderRefundStatus.SUCCEEDED, 11_999L)
                )
        );

        assertEquals(
                "Payment provider returned unexpected refund details",
                exception.getMessage()
        );

        assertAll(
                () -> assertEquals(RefundState.REQUESTED, refund.getStatus()),
                () -> assertNull(refund.getProviderRefundId()),
                () -> assertEquals(PaymentState.REFUND_PENDING, payment.getStatus()),
                () -> assertEquals(BigDecimal.ZERO, payment.getRefundedAmount())
        );
    }

    @Test
    void shouldRecordProviderCheckWithoutChangingUnchangedRefundStatus() {
        LocalDateTime originalStatusUpdatedAt = CURRENT_TIME.minusMinutes(10);

        Payment payment = createPaymentAwaitingRefund();
        PaymentRefund refund = createRequestedRefund(payment, new BigDecimal("120.00"));
        refund.setProviderRefundId(PROVIDER_REFUND_ID);
        refund.setStatus(RefundState.PENDING);
        refund.setStatusUpdatedAt(originalStatusUpdatedAt);

        PaymentRefundReconciliationCandidate candidate = createReconciliationCandidate();

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));
        when(paymentRefundRepository.findByIdForUpdate(REFUND_ID))
                .thenReturn(Optional.of(refund));

        paymentRefundMetadataPersistenceService.reconcileProviderResult(
                candidate,
                createProviderSnapshot(ProviderRefundStatus.PENDING, 12_000L)
        );

        assertAll(
                () -> assertEquals(RefundState.PENDING, refund.getStatus()),
                () -> assertEquals(originalStatusUpdatedAt, refund.getStatusUpdatedAt()),
                () -> assertEquals(CURRENT_TIME, refund.getProviderStatusCheckedAt()),
                () -> assertEquals(PaymentState.REFUND_PENDING, payment.getStatus())
        );
    }

    @Test
    void shouldApplySuccessfulRefundDuringReconciliation() {
        Payment payment = createPaymentAwaitingRefund();
        PaymentRefund refund = createRequestedRefund(payment, new BigDecimal("120.00"));
        refund.setProviderRefundId(PROVIDER_REFUND_ID);
        refund.setStatus(RefundState.PENDING);

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));
        when(paymentRefundRepository.findByIdForUpdate(REFUND_ID))
                .thenReturn(Optional.of(refund));

        paymentRefundMetadataPersistenceService.reconcileProviderResult(
                createReconciliationCandidate(),
                createProviderSnapshot(ProviderRefundStatus.SUCCEEDED, 12_000L)
        );

        assertAll(
                () -> assertEquals(RefundState.SUCCEEDED, refund.getStatus()),
                () -> assertEquals(CURRENT_TIME, refund.getStatusUpdatedAt()),
                () -> assertEquals(CURRENT_TIME, refund.getProviderStatusCheckedAt()),
                () -> assertEquals(CURRENT_TIME, refund.getCompletedAt()),
                () -> assertEquals(PaymentState.REFUNDED, payment.getStatus()),
                () -> assertEquals(new BigDecimal("120.00"), payment.getRefundedAmount())
        );
    }

    @Test
    void shouldRejectReconciliationWhenRefundNoLongerRequiresIt() {
        Payment payment = createPaymentAwaitingRefund();
        PaymentRefund refund = createRequestedRefund(payment, new BigDecimal("120.00"));
        refund.setProviderRefundId(PROVIDER_REFUND_ID);
        refund.setStatus(RefundState.SUCCEEDED);
        refund.setCompletedAt(CURRENT_TIME.minusMinutes(1));

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));
        when(paymentRefundRepository.findByIdForUpdate(REFUND_ID))
                .thenReturn(Optional.of(refund));

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> paymentRefundMetadataPersistenceService.reconcileProviderResult(
                        createReconciliationCandidate(),
                        createProviderSnapshot(ProviderRefundStatus.SUCCEEDED, 12_000L)
                )
        );

        assertEquals(
                "Payment refund no longer requires reconciliation",
                exception.getMessage()
        );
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

    private Payment createPaymentAwaitingRefund() {
        Payment payment = createPayment();
        payment.setStatus(PaymentState.REFUND_PENDING);
        payment.setStatusUpdatedAt(CURRENT_TIME.minusMinutes(5));

        return payment;
    }

    private PaymentRefund createRequestedRefund(Payment payment, BigDecimal amount) {
        return PaymentRefund.builder()
                .id(REFUND_ID)
                .payment(payment)
                .provider(PaymentProvider.STRIPE)
                .status(RefundState.REQUESTED)
                .amount(amount)
                .currency(PaymentCurrency.EUR)
                .statusUpdatedAt(CURRENT_TIME.minusMinutes(5))
                .build();
    }

    private PaymentRefundRequest createRefundRequest(BigDecimal amount) {
        return new PaymentRefundRequest(
                REFUND_ID,
                PAYMENT_ID,
                PROVIDER_PAYMENT_ID,
                amount,
                PaymentCurrency.EUR
        );
    }

    private PaymentRefundReconciliationCandidate createReconciliationCandidate() {
        return new PaymentRefundReconciliationCandidate(
                REFUND_ID,
                PAYMENT_ID,
                PROVIDER_REFUND_ID
        );
    }

    private ProviderRefundSnapshot createProviderSnapshot(
            ProviderRefundStatus status,
            long amountInMinorUnits
    ) {
        return new ProviderRefundSnapshot(
                PaymentProvider.STRIPE,
                PROVIDER_REFUND_ID,
                PROVIDER_PAYMENT_ID,
                status,
                amountInMinorUnits,
                "eur"
        );
    }
}
