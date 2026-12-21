package com.driftify.payment.gateway;

import com.driftify.payment.model.enumeration.PaymentProvider;

import java.time.Instant;

public record PaymentWebhookEvent(
        String eventId,
        PaymentProvider provider,
        PaymentWebhookEventType type,
        String providerPaymentId,
        Instant occurredAt
) {
}