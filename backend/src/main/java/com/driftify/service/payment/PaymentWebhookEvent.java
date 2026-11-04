package com.driftify.service.payment;

import com.driftify.model.enumeration.PaymentProvider;

import java.time.Instant;

public record PaymentWebhookEvent(
        String eventId,
        PaymentProvider provider,
        PaymentWebhookEventType type,
        String providerPaymentId,
        Instant occurredAt
) {
}