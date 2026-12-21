package com.driftify.payment.exception;

public class InvalidPaymentWebhookException extends RuntimeException {

    public InvalidPaymentWebhookException(String message) {
        super(message);
    }

    public InvalidPaymentWebhookException(String message, Throwable cause) {
        super(message, cause);
    }
}