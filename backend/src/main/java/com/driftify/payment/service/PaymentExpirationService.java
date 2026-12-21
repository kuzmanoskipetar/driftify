package com.driftify.payment.service;

import com.driftify.payment.service.PaymentExpirationCandidate;

public interface PaymentExpirationService {

    boolean expirePayment(PaymentExpirationCandidate candidate);
}
