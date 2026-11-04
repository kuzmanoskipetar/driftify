package com.driftify.service.payment;

public enum PaymentWebhookEventType {
    PROCESSING,
    SUCCEEDED,
    PAYMENT_FAILED,
    CANCELLED
}