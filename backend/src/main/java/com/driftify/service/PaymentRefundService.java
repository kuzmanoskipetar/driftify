package com.driftify.service;

import com.driftify.service.payment.PaymentRefundReconciliationCandidate;
import com.driftify.service.payment.PaymentRefundRequest;

public interface PaymentRefundService {

    void refundPayment(Long paymentId);

    void retryRefund(Long paymentId, Long refundId);

    void reconcileRefund(PaymentRefundReconciliationCandidate candidate);

    void executePreparedRefund(PaymentRefundRequest request);
}
