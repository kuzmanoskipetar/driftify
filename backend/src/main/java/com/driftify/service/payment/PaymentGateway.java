package com.driftify.service.payment;

public interface PaymentGateway {

    CreatedPaymentIntent createPaymentIntent(PaymentIntentRequest request);

    CreatedPaymentIntent retrievePaymentIntent(String providerPaymentId);

    ProviderPaymentSnapshot retrievePaymentSnapshot(String providerPaymentId);

    ProviderPaymentSnapshot cancelPaymentIntent(String providerPaymentId);

    ProviderRefundSnapshot createRefund(PaymentRefundRequest request);

    ProviderRefundSnapshot retrieveRefundSnapshot(String providerRefundId);
}