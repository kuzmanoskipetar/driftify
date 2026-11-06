package com.driftify.service;

public interface PaymentWebhookService {

    void processWebhook(String payload, String signature);
}