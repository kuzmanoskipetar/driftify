package com.driftify.service.payment;

public enum ProviderPaymentStatus {
    AWAITING_PAYMENT_METHOD,
    AWAITING_CONFIRMATION,
    AWAITING_CUSTOMER_ACTION,
    PROCESSING,
    AUTHORIZED,
    SUCCEEDED,
    CANCELLED
}