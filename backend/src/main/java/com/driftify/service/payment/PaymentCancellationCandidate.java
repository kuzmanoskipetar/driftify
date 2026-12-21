package com.driftify.service.payment;

import com.driftify.payment.model.enumeration.PaymentProvider;

public record PaymentCancellationCandidate(
        Long paymentId,
        PaymentProvider provider,
        String providerPaymentId
) {
}
