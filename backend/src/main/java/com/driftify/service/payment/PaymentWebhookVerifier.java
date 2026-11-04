package com.driftify.service.payment;

import java.util.Optional;

public interface PaymentWebhookVerifier {

    Optional<PaymentWebhookEvent> verifyAndParse(String payload, String signature);
}