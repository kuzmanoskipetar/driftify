package com.driftify.service.payment;

public record CreatedPaymentIntent(
        String providerPaymentId,
        String clientSecret
) {
}