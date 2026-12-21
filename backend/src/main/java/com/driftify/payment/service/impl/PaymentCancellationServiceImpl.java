package com.driftify.payment.service.impl;

import com.driftify.exception.InvalidOperationException;
import com.driftify.payment.gateway.PaymentGateway;
import com.driftify.payment.gateway.ProviderPaymentSnapshot;
import com.driftify.payment.gateway.ProviderPaymentStatus;
import com.driftify.payment.service.PaymentCancellationService;
import com.driftify.payment.service.PaymentCancellationCandidate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
@RequiredArgsConstructor
public class PaymentCancellationServiceImpl implements PaymentCancellationService {

    private final PaymentGateway paymentGateway;
    private final PaymentCancellationPersistenceService paymentCancellationPersistenceService;

    @Override
    public void cancelProviderPayment(PaymentCancellationCandidate candidate) {
        ProviderPaymentSnapshot snapshot;

        try {
            snapshot = paymentGateway.retrievePaymentSnapshot(candidate.providerPaymentId());
        } catch (RuntimeException exception) {
            paymentCancellationPersistenceService.recordProviderCancellationCheck(candidate);
            throw exception;
        }

        validateProviderIdentity(candidate, snapshot);

        switch (snapshot.status()) {
            case AWAITING_PAYMENT_METHOD,
                 AWAITING_CONFIRMATION,
                 AWAITING_CUSTOMER_ACTION -> cancelAwaitingPayment(candidate);

            case CANCELLED -> paymentCancellationPersistenceService.confirmProviderCancellation(candidate);

            case PROCESSING,
                 AUTHORIZED -> paymentCancellationPersistenceService.recordProviderCancellationCheck(candidate);

            case SUCCEEDED -> paymentCancellationPersistenceService.prepareRefundForCollectedPayment(candidate, snapshot);
        }
    }

    private void cancelAwaitingPayment(PaymentCancellationCandidate candidate) {
        ProviderPaymentSnapshot snapshot;

        try {
            snapshot = paymentGateway.cancelPaymentIntent(candidate.providerPaymentId());
        } catch (RuntimeException exception) {
            paymentCancellationPersistenceService.recordProviderCancellationCheck(candidate);
            throw exception;
        }

        validateProviderIdentity(candidate, snapshot);

        if (snapshot.status() != ProviderPaymentStatus.CANCELLED) {
            throw new InvalidOperationException("Payment provider did not cancel the payment");
        }

        paymentCancellationPersistenceService.confirmProviderCancellation(candidate);
    }

    private void validateProviderIdentity(PaymentCancellationCandidate candidate, ProviderPaymentSnapshot snapshot) {
        if (snapshot.provider() != candidate.provider() ||
                !Objects.equals(snapshot.providerPaymentId(), candidate.providerPaymentId())) {
            throw new InvalidOperationException("Provider payment does not match the cancellation candidate");
        }
    }
}
