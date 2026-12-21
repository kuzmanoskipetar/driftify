package com.driftify.payment.service;

import com.driftify.payment.model.enumeration.PaymentProvider;

public record PaymentCancellationCandidate(
        Long paymentId,
        PaymentProvider provider,
        String providerPaymentId
) {
}
