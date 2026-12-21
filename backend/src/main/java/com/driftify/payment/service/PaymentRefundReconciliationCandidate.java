package com.driftify.payment.service;

public record PaymentRefundReconciliationCandidate(
        Long refundId,
        Long paymentId,
        String providerRefundId
) {
}
