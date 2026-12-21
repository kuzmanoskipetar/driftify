package com.driftify.payment.service;

import com.driftify.payment.service.PaymentRefundReconciliationCandidate;
import com.driftify.payment.gateway.PaymentRefundRequest;

public interface PaymentRefundService {

    void refundPayment(Long paymentId);

    void retryRefund(Long paymentId, Long refundId);

    void reconcileRefund(PaymentRefundReconciliationCandidate candidate);

    void executePreparedRefund(PaymentRefundRequest request);
}
