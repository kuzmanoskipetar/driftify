package com.driftify.service.payment;

import com.driftify.payment.model.enumeration.PaymentProvider;

public record PaymentExpirationCandidate(
        Long paymentId,
        Long rentalId,
        Long carId,
        PaymentProvider provider,
        String providerPaymentId
) {

    public boolean hasProviderReference() {
        return provider != null && providerPaymentId != null;
    }
}
