package com.driftify.payment.gateway;

import com.driftify.payment.model.enumeration.PaymentCurrency;

import java.math.BigDecimal;

public record PaymentIntentRequest(
        Long paymentId,
        Long rentalId,
        BigDecimal amount,
        PaymentCurrency currency
) {
}