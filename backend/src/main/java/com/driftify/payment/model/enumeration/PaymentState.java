package com.driftify.payment.model.enumeration;

public enum PaymentState {
    REQUIRES_PAYMENT,
    PROCESSING,
    SUCCEEDED,
    CANCELLED,
    REFUND_PENDING,
    PARTIALLY_REFUNDED,
    REFUNDED
}