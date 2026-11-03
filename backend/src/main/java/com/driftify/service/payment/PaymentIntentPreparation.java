package com.driftify.service.payment;

import com.driftify.model.enumeration.PaymentProvider;

import java.time.LocalDateTime;

public record PaymentIntentPreparation(
        PaymentIntentRequest request,
        PaymentProvider provider,
        String providerPaymentId,
        LocalDateTime paymentDueAt
) {

    public boolean hasProviderReference() {
        return provider != null && providerPaymentId != null;
    }
}