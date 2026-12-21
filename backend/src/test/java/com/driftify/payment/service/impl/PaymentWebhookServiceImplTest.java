package com.driftify.payment.service.impl;

import com.driftify.payment.exception.InvalidPaymentWebhookException;
import com.driftify.payment.exception.PaymentProviderException;
import com.driftify.payment.gateway.PaymentGateway;
import com.driftify.payment.gateway.PaymentWebhookEvent;
import com.driftify.payment.gateway.PaymentWebhookEventType;
import com.driftify.payment.gateway.PaymentWebhookVerifier;
import com.driftify.payment.gateway.ProviderPaymentSnapshot;
import com.driftify.payment.gateway.ProviderPaymentStatus;
import com.driftify.payment.model.enumeration.PaymentProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentWebhookServiceImplTest {

    private static final String PAYLOAD = "{\"type\":\"payment_intent.succeeded\"}";
    private static final String SIGNATURE = "t=1762500000,v1=valid-signature";
    private static final String PROVIDER_PAYMENT_ID = "pi_driftify_123";

    @Mock
    private PaymentWebhookVerifier paymentWebhookVerifier;

    @Mock
    private PaymentGateway paymentGateway;

    @Mock
    private PaymentWebhookPersistenceService paymentWebhookPersistenceService;

    private PaymentWebhookServiceImpl paymentWebhookService;

    @BeforeEach
    void setUp() {
        paymentWebhookService = new PaymentWebhookServiceImpl(
                paymentWebhookVerifier,
                paymentGateway,
                paymentWebhookPersistenceService
        );
    }

    @Test
    void shouldProcessRelevantPaymentWebhook() {
        PaymentWebhookEvent event = createEvent();
        ProviderPaymentSnapshot snapshot = createSnapshot();

        when(paymentWebhookVerifier.verifyAndParse(PAYLOAD, SIGNATURE))
                .thenReturn(Optional.of(event));
        when(paymentGateway.retrievePaymentSnapshot(PROVIDER_PAYMENT_ID))
                .thenReturn(snapshot);

        paymentWebhookService.processWebhook(PAYLOAD, SIGNATURE);

        InOrder callOrder = inOrder(
                paymentWebhookVerifier,
                paymentGateway,
                paymentWebhookPersistenceService
        );

        callOrder.verify(paymentWebhookVerifier).verifyAndParse(PAYLOAD, SIGNATURE);
        callOrder.verify(paymentGateway).retrievePaymentSnapshot(PROVIDER_PAYMENT_ID);
        callOrder.verify(paymentWebhookPersistenceService).processPaymentUpdate(event, snapshot);
    }

    @Test
    void shouldIgnoreValidUnsupportedPaymentWebhook() {
        when(paymentWebhookVerifier.verifyAndParse(PAYLOAD, SIGNATURE))
                .thenReturn(Optional.empty());

        paymentWebhookService.processWebhook(PAYLOAD, SIGNATURE);

        verify(paymentWebhookVerifier).verifyAndParse(PAYLOAD, SIGNATURE);
        verifyNoInteractions(paymentGateway, paymentWebhookPersistenceService);
    }

    @Test
    void shouldStopWhenPaymentWebhookIsInvalid() {
        InvalidPaymentWebhookException webhookException = new InvalidPaymentWebhookException("Invalid payment webhook");

        when(paymentWebhookVerifier.verifyAndParse(PAYLOAD, SIGNATURE))
                .thenThrow(webhookException);

        InvalidPaymentWebhookException thrownException = assertThrows(
                InvalidPaymentWebhookException.class,
                () -> paymentWebhookService.processWebhook(PAYLOAD, SIGNATURE)
        );

        assertSame(webhookException, thrownException);

        verifyNoInteractions(paymentGateway, paymentWebhookPersistenceService);
    }

    @Test
    void shouldNotPersistPaymentUpdateWhenProviderCallFails() {
        PaymentWebhookEvent event = createEvent();
        PaymentProviderException providerException = new PaymentProviderException("Failed to retrieve payment from the payment provider");

        when(paymentWebhookVerifier.verifyAndParse(PAYLOAD, SIGNATURE))
                .thenReturn(Optional.of(event));
        when(paymentGateway.retrievePaymentSnapshot(PROVIDER_PAYMENT_ID))
                .thenThrow(providerException);

        PaymentProviderException thrownException = assertThrows(
                PaymentProviderException.class,
                () -> paymentWebhookService.processWebhook(PAYLOAD, SIGNATURE)
        );

        assertSame(providerException, thrownException);

        verify(paymentWebhookPersistenceService, never()).processPaymentUpdate(
                any(PaymentWebhookEvent.class),
                any(ProviderPaymentSnapshot.class)
        );
    }

    private PaymentWebhookEvent createEvent() {
        return new PaymentWebhookEvent(
                "evt_driftify_123",
                PaymentProvider.STRIPE,
                PaymentWebhookEventType.SUCCEEDED,
                PROVIDER_PAYMENT_ID,
                Instant.parse("2026-11-07T12:00:00Z")
        );
    }

    private ProviderPaymentSnapshot createSnapshot() {
        return new ProviderPaymentSnapshot(
                PaymentProvider.STRIPE,
                PROVIDER_PAYMENT_ID,
                ProviderPaymentStatus.SUCCEEDED,
                12000L,
                12000L,
                "eur"
        );
    }
}
