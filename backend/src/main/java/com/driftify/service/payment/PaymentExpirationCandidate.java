package com.driftify.service.payment;

public record PaymentExpirationCandidate(
        Long paymentId,
        Long rentalId,
        Long carId,
        String providerPaymentId
) {
}
