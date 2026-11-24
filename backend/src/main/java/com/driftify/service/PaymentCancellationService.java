package com.driftify.service;

import com.driftify.service.payment.PaymentCancellationCandidate;

public interface PaymentCancellationService {

    void cancelProviderPayment(PaymentCancellationCandidate candidate);
}
