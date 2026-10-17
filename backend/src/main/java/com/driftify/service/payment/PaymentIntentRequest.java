package com.driftify.service.payment;

import com.driftify.model.enumeration.PaymentCurrency;

import java.math.BigDecimal;

public record PaymentIntentRequest(
        Long paymentId,
        Long rentalId,
        BigDecimal amount,
        PaymentCurrency currency
) {
}