package com.driftify.service.payment;

public interface PaymentGateway {

    CreatedPaymentIntent createPaymentIntent(PaymentIntentRequest request);
}