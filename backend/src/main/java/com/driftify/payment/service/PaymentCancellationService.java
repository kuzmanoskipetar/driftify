package com.driftify.payment.service;

import com.driftify.payment.service.PaymentCancellationCandidate;

public interface PaymentCancellationService {

    void cancelProviderPayment(PaymentCancellationCandidate candidate);
}
