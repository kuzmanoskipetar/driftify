package com.driftify.service.imple;

import com.driftify.service.PaymentWebhookService;
import com.driftify.service.payment.PaymentGateway;
import com.driftify.service.payment.PaymentWebhookEvent;
import com.driftify.service.payment.PaymentWebhookVerifier;
import com.driftify.service.payment.ProviderPaymentSnapshot;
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