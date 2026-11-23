package com.driftify.service.imple;

import com.driftify.service.PaymentRefundService;
import com.driftify.service.payment.PaymentGateway;
import com.driftify.service.payment.PaymentRefundRequest;
import com.driftify.service.payment.ProviderRefundSnapshot;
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

        ProviderRefundSnapshot snapshot = paymentGateway.createRefund(request);

        paymentRefundMetadataPersistenceService.saveProviderResult(request, snapshot);
    }
}
