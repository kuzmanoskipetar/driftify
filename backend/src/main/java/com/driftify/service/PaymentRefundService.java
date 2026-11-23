package com.driftify.service;

import com.driftify.service.payment.PaymentRefundReconciliationCandidate;

public interface PaymentRefundService {

    void refundPayment(Long paymentId);

    void retryRefund(Long paymentId, Long refundId);

    void reconcileRefund(PaymentRefundReconciliationCandidate candidate);
}
