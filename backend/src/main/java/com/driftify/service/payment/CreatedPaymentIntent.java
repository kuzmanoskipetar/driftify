package com.driftify.service.payment;

import com.driftify.payment.model.enumeration.PaymentProvider;

public record CreatedPaymentIntent(
        PaymentProvider provider,
        String providerPaymentId,
        String clientSecret
) {
}