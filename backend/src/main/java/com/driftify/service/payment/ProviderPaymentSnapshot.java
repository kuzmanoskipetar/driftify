package com.driftify.service.payment;

import com.driftify.payment.model.enumeration.PaymentProvider;

public record ProviderPaymentSnapshot(
        PaymentProvider provider,
        String providerPaymentId,
        ProviderPaymentStatus status,
        long amountInMinorUnits,
        long receivedAmountInMinorUnits,
        String currency
) {
}