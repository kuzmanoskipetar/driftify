package com.driftify.payment.gateway;

public enum ProviderPaymentStatus {
    AWAITING_PAYMENT_METHOD,
    AWAITING_CONFIRMATION,
    AWAITING_CUSTOMER_ACTION,
    PROCESSING,
    AUTHORIZED,
    SUCCEEDED,
    CANCELLED
}