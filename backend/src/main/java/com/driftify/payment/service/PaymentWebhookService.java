package com.driftify.payment.service;

public interface PaymentWebhookService {

    void processWebhook(String payload, String signature);
}