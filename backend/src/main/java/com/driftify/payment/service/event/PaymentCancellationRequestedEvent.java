package com.driftify.payment.service.event;

import com.driftify.payment.service.PaymentCancellationCandidate;

public record PaymentCancellationRequestedEvent(PaymentCancellationCandidate candidate) {
}
