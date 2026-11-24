package com.driftify.service.payment;

import com.driftify.model.enumeration.PaymentProvider;

public record PaymentCancellationCandidate(
        Long paymentId,
        PaymentProvider provider,
        String providerPaymentId
) {
}
