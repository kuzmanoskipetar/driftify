package com.driftify.payment.service.impl;

import com.driftify.payment.exception.PaymentProviderException;
import com.driftify.payment.gateway.PaymentGateway;
import com.driftify.payment.gateway.ProviderPaymentSnapshot;
import com.driftify.payment.gateway.ProviderPaymentStatus;
import com.driftify.payment.model.enumeration.PaymentProvider;
import com.driftify.payment.service.PaymentCancellationCandidate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentCancellationServiceImplTest {

    private static final String PROVIDER_PAYMENT_ID = "pi_cancel_test";

    private static final PaymentCancellationCandidate CANDIDATE =
            new PaymentCancellationCandidate(50L, PaymentProvider.STRIPE, PROVIDER_PAYMENT_ID);

    @Mock
    private PaymentGateway paymentGateway;

    @Mock
    private PaymentCancellationPersistenceService persistenceService;

    private PaymentCancellationServiceImpl paymentCancellationService;

    @BeforeEach
    void setUp() {
        paymentCancellationService = new PaymentCancellationServiceImpl(
                paymentGateway,
                persistenceService
        );
    }

    @Test
    void shouldCancelProviderPaymentAwaitingCustomerAction() {
        when(paymentGateway.retrievePaymentSnapshot(PROVIDER_PAYMENT_ID))
                .thenReturn(snapshot(ProviderPaymentStatus.AWAITING_CUSTOMER_ACTION));
        when(paymentGateway.cancelPaymentIntent(PROVIDER_PAYMENT_ID))
                .thenReturn(snapshot(ProviderPaymentStatus.CANCELLED));

        paymentCancellationService.cancelProviderPayment(CANDIDATE);

        verify(persistenceService).confirmProviderCancellation(CANDIDATE);
    }

    @Test
    void shouldConfirmAlreadyCancelledProviderPayment() {
        when(paymentGateway.retrievePaymentSnapshot(PROVIDER_PAYMENT_ID))
                .thenReturn(snapshot(ProviderPaymentStatus.CANCELLED));

        paymentCancellationService.cancelProviderPayment(CANDIDATE);

        verify(persistenceService).confirmProviderCancellation(CANDIDATE);
        verify(paymentGateway, never()).cancelPaymentIntent(anyString());
    }

    @Test
    void shouldPrepareRefundWhenProviderPaymentSucceededDuringCancellation() {
        ProviderPaymentSnapshot snapshot = snapshot(ProviderPaymentStatus.SUCCEEDED);

        when(paymentGateway.retrievePaymentSnapshot(PROVIDER_PAYMENT_ID))
                .thenReturn(snapshot);

        paymentCancellationService.cancelProviderPayment(CANDIDATE);

        verify(persistenceService).prepareRefundForCollectedPayment(CANDIDATE, snapshot);
    }

    @Test
    void shouldDeferProcessingProviderPayment() {
        when(paymentGateway.retrievePaymentSnapshot(PROVIDER_PAYMENT_ID))
                .thenReturn(snapshot(ProviderPaymentStatus.PROCESSING));

        paymentCancellationService.cancelProviderPayment(CANDIDATE);

        verify(persistenceService).recordProviderCancellationCheck(CANDIDATE);
        verify(paymentGateway, never()).cancelPaymentIntent(anyString());
    }

    @Test
    void shouldRecordProviderCheckWhenRetrievalFails() {
        PaymentProviderException providerException = new PaymentProviderException("Stripe unavailable");

        when(paymentGateway.retrievePaymentSnapshot(PROVIDER_PAYMENT_ID))
                .thenThrow(providerException);

        PaymentProviderException thrownException = assertThrows(
                PaymentProviderException.class,
                () -> paymentCancellationService.cancelProviderPayment(CANDIDATE)
        );

        assertSame(providerException, thrownException);

        verify(persistenceService).recordProviderCancellationCheck(CANDIDATE);
    }

    private ProviderPaymentSnapshot snapshot(ProviderPaymentStatus status) {
        return new ProviderPaymentSnapshot(
                PaymentProvider.STRIPE,
                PROVIDER_PAYMENT_ID,
                status,
                12_000L,
                status == ProviderPaymentStatus.SUCCEEDED ? 12_000L : 0L,
                "eur"
        );
    }
}
