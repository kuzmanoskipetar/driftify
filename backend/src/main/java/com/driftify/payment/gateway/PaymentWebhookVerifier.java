package com.driftify.payment.gateway;

import java.util.Optional;

public interface PaymentWebhookVerifier {

    Optional<PaymentWebhookEvent> verifyAndParse(String payload, String signature);
}