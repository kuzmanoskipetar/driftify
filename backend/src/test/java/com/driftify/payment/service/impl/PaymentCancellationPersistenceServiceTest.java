package com.driftify.payment.service.impl;

import com.driftify.payment.model.Payment;
import com.driftify.rental.model.Rental;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.payment.model.enumeration.PaymentCurrency;
import com.driftify.payment.model.enumeration.PaymentProvider;
import com.driftify.payment.model.enumeration.PaymentState;
import com.driftify.payment.repository.PaymentRepository;
import com.driftify.payment.service.event.PaymentRefundRequestedEvent;
import com.driftify.payment.service.PaymentCancellationCandidate;
import com.driftify.payment.gateway.PaymentRefundRequest;
import com.driftify.payment.gateway.ProviderPaymentSnapshot;
import com.driftify.payment.gateway.ProviderPaymentStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentCancellationPersistenceServiceTest {

    private static final Long PAYMENT_ID = 50L;
    private static final String PROVIDER_PAYMENT_ID = "pi_cancel_test";
    private static final LocalDateTime CURRENT_TIME = LocalDateTime.of(2026, 11, 24, 12, 0);

    private static final PaymentCancellationCandidate CANDIDATE =
            new PaymentCancellationCandidate(PAYMENT_ID, PaymentProvider.STRIPE, PROVIDER_PAYMENT_ID);

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentRefundMetadataPersistenceService refundPersistenceService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private PaymentCancellationPersistenceService cancellationPersistenceService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                CURRENT_TIME.toInstant(ZoneOffset.UTC),
                ZoneOffset.UTC
        );

        cancellationPersistenceService = new PaymentCancellationPersistenceService(
                paymentRepository,
                refundPersistenceService,
                eventPublisher,
                clock
        );
    }

    @Test
    void shouldConfirmProviderCancellation() {
        Payment payment = createCancelledPayment();

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));

        cancellationPersistenceService.confirmProviderCancellation(CANDIDATE);

        assertEquals(CURRENT_TIME, payment.getProviderCancelledAt());
    }

    @Test
    void shouldRecordProviderCancellationCheck() {
        Payment payment = createCancelledPayment();

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));

        cancellationPersistenceService.recordProviderCancellationCheck(CANDIDATE);

        assertEquals(CURRENT_TIME, payment.getProviderCancellationCheckedAt());
    }

    @Test
    void shouldRecordProviderCancellationCheckForExpiredRental() {
        Payment payment = createCancelledPayment();
        payment.getRental().setStatus(RentalStatus.EXPIRED);

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));

        cancellationPersistenceService.recordProviderCancellationCheck(CANDIDATE);

        assertEquals(CURRENT_TIME, payment.getProviderCancellationCheckedAt());
    }

    @Test
    void shouldPrepareRefundWhenCancelledProviderPaymentWasCollected() {
        Payment payment = createCancelledPayment();
        PaymentRefundRequest request = mock(PaymentRefundRequest.class);
        ProviderPaymentSnapshot snapshot = new ProviderPaymentSnapshot(
                PaymentProvider.STRIPE,
                PROVIDER_PAYMENT_ID,
                ProviderPaymentStatus.SUCCEEDED,
                12_000L,
                12_000L,
                "eur"
        );

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));
        when(refundPersistenceService.prepareRefund(PAYMENT_ID))
                .thenReturn(request);

        cancellationPersistenceService.prepareRefundForCollectedPayment(CANDIDATE, snapshot);

        assertEquals(CURRENT_TIME, payment.getPaidAt());

        verify(refundPersistenceService).prepareRefund(PAYMENT_ID);
        verify(eventPublisher).publishEvent(new PaymentRefundRequestedEvent(request));
    }

    private Payment createCancelledPayment() {
        Rental rental = Rental.builder()
                .status(RentalStatus.CANCELLED)
                .build();

        return Payment.builder()
                .id(PAYMENT_ID)
                .rental(rental)
                .status(PaymentState.CANCELLED)
                .provider(PaymentProvider.STRIPE)
                .providerPaymentId(PROVIDER_PAYMENT_ID)
                .currency(PaymentCurrency.EUR)
                .grossAmount(new BigDecimal("120.00"))
                .refundedAmount(BigDecimal.ZERO)
                .build();
    }
}
