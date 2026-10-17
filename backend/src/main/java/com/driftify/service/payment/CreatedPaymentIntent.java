package com.driftify.service.payment;

import com.driftify.model.enumeration.PaymentProvider;

public record CreatedPaymentIntent(
        PaymentProvider provider,
        String providerPaymentId,
        String clientSecret
) {
}