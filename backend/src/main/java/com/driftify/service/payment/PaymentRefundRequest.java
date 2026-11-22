package com.driftify.service.payment;

import com.driftify.model.enumeration.PaymentCurrency;

import java.math.BigDecimal;

public record PaymentRefundRequest(
        Long refundId,
        Long paymentId,
        String providerPaymentId,
        BigDecimal amount,
        PaymentCurrency currency
) {
}
