package com.driftify.payment.gateway;

import com.driftify.payment.model.enumeration.PaymentCurrency;

import java.math.BigDecimal;

public record PaymentRefundRequest(
        Long refundId,
        Long paymentId,
        String providerPaymentId,
        BigDecimal amount,
        PaymentCurrency currency
) {
}
