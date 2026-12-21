package com.driftify.payment.service.impl;

import com.driftify.payment.service.PaymentRefundService;
import com.driftify.payment.gateway.PaymentGateway;
import com.driftify.payment.gateway.PaymentRefundRequest;
import com.driftify.payment.service.PaymentRefundReconciliationCandidate;
import com.driftify.payment.gateway.ProviderRefundSnapshot;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PaymentRefundServiceImpl implements PaymentRefundService {

    private final PaymentRefundMetadataPersistenceService paymentRefundMetadataPersistenceService;
    private final PaymentGateway paymentGateway;

    @Override
    public void refundPayment(Long paymentId) {
        PaymentRefundRequest request = paymentRefundMetadataPersistenceService.prepareRefund(paymentId);

        executeRefund(request);
    }

    @Override
    public void retryRefund(Long paymentId, Long refundId) {
        PaymentRefundRequest request = paymentRefundMetadataPersistenceService.prepareRefundRetry(paymentId, refundId);

        executeRefund(request);
    }

    @Override
    public void reconcileRefund(PaymentRefundReconciliationCandidate candidate) {
        ProviderRefundSnapshot snapshot = paymentGateway.retrieveRefundSnapshot(candidate.providerRefundId());

        paymentRefundMetadataPersistenceService.reconcileProviderResult(candidate, snapshot);
    }

    @Override
    public void executePreparedRefund(PaymentRefundRequest request) {
        executeRefund(request);
    }

    private void executeRefund(PaymentRefundRequest request) {
        ProviderRefundSnapshot snapshot = paymentGateway.createRefund(request);

        paymentRefundMetadataPersistenceService.saveProviderResult(request, snapshot);
    }
}
