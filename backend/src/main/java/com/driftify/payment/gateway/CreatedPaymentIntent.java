package com.driftify.payment.gateway;

import com.driftify.payment.model.enumeration.PaymentProvider;

public record CreatedPaymentIntent(
        PaymentProvider provider,
        String providerPaymentId,
        String clientSecret
) {
}