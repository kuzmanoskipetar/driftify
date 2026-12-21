package com.driftify.service.payment;

import com.driftify.payment.model.enumeration.PaymentProvider;

public record ProviderRefundSnapshot(
        PaymentProvider provider,
        String providerRefundId,
        String providerPaymentId,
        ProviderRefundStatus status,
        long amountInMinorUnits,
        String currency
) {
}
