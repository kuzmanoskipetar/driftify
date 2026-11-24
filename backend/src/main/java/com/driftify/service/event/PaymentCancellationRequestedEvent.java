package com.driftify.service.event;

import com.driftify.service.payment.PaymentCancellationCandidate;

public record PaymentCancellationRequestedEvent(PaymentCancellationCandidate candidate) {
}
