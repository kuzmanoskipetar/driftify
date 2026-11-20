package com.driftify.service;

import com.driftify.service.payment.PaymentExpirationCandidate;

public interface PaymentExpirationService {

    boolean expirePayment(PaymentExpirationCandidate candidate);
}
