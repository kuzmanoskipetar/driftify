package com.driftify.payment.gateway;

public enum PaymentWebhookEventType {
    PROCESSING,
    SUCCEEDED,
    PAYMENT_FAILED,
    CANCELLED
}