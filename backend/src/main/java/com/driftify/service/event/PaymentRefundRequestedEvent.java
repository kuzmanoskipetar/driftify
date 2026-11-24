package com.driftify.service.event;

import com.driftify.service.payment.PaymentRefundRequest;

public record PaymentRefundRequestedEvent(PaymentRefundRequest request) {
}
