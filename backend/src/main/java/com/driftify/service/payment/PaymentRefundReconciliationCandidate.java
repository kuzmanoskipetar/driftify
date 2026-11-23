package com.driftify.service.payment;

public record PaymentRefundReconciliationCandidate(
        Long refundId,
        Long paymentId,
        String providerRefundId
) {
}
