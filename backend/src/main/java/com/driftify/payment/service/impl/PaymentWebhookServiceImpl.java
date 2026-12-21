package com.driftify.payment.service.impl;

import com.driftify.payment.service.PaymentWebhookService;
import com.driftify.payment.gateway.PaymentGateway;
import com.driftify.payment.gateway.PaymentWebhookEvent;
import com.driftify.payment.gateway.PaymentWebhookVerifier;
import com.driftify.payment.gateway.ProviderPaymentSnapshot;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PaymentWebhookServiceImpl implements PaymentWebhookService {

    private final PaymentWebhookVerifier paymentWebhookVerifier;
    private final PaymentGateway paymentGateway;
    private final PaymentWebhookPersistenceService paymentWebhookPersistenceService;

    @Override
    public void processWebhook(String payload, String signature) {
        Optional<PaymentWebhookEvent> verifiedEvent = paymentWebhookVerifier.verifyAndParse(payload, signature);

        if (verifiedEvent.isEmpty()) {
            return;
        }

        PaymentWebhookEvent event = verifiedEvent.get();

        ProviderPaymentSnapshot snapshot = paymentGateway.retrievePaymentSnapshot(event.providerPaymentId());

        paymentWebhookPersistenceService.processPaymentUpdate(event, snapshot);
    }
}