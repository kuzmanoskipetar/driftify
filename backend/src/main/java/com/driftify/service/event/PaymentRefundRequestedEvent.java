package com.driftify.service.event;

import com.driftify.payment.gateway.PaymentRefundRequest;

public record PaymentRefundRequestedEvent(PaymentRefundRequest request) {
}
