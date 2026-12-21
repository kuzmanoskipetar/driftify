package com.driftify.payment.service;

public record PaymentRefundRecoveryCandidate(
        Long refundId,
        Long paymentId
) {
}
