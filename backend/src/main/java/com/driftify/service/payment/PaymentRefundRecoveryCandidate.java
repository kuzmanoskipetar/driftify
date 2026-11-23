package com.driftify.service.payment;

public record PaymentRefundRecoveryCandidate(
        Long refundId,
        Long paymentId
) {
}
