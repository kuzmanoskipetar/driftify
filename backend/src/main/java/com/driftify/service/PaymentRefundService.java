package com.driftify.service;

public interface PaymentRefundService {

    void refundPayment(Long paymentId);

    void retryRefund(Long refundId);
}
