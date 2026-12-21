package com.driftify.payment.service.impl;

import com.driftify.exception.InvalidOperationException;
import com.driftify.payment.service.PaymentExpirationService;
import com.driftify.payment.service.PaymentExpirationCandidate;
import com.driftify.payment.gateway.PaymentGateway;
import com.driftify.payment.gateway.ProviderPaymentSnapshot;
import com.driftify.payment.gateway.ProviderPaymentStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
@RequiredArgsConstructor
public class PaymentExpirationServiceImpl implements PaymentExpirationService {

    private final PaymentGateway paymentGateway;
    private final PaymentExpirationPersistenceService paymentExpirationPersistenceService;

    @Override
    public boolean expirePayment(PaymentExpirationCandidate candidate) {
        validateProviderReference(candidate);

        if (!candidate.hasProviderReference()) {
            return paymentExpirationPersistenceService.expireIfStillEligible(candidate);
        }

        ProviderPaymentSnapshot snapshot = paymentGateway.retrievePaymentSnapshot(candidate.providerPaymentId());

        validateProviderIdentity(candidate, snapshot);

        return handleProviderState(candidate, snapshot);
    }

    private boolean handleProviderState(PaymentExpirationCandidate candidate, ProviderPaymentSnapshot snapshot) {
        return switch (snapshot.status()) {
            case AWAITING_PAYMENT_METHOD,
                 AWAITING_CONFIRMATION,
                 AWAITING_CUSTOMER_ACTION -> cancelProviderPaymentAndExpire(candidate);

            case CANCELLED -> paymentExpirationPersistenceService.expireIfStillEligible(candidate);

            case PROCESSING,
                 AUTHORIZED,
                 SUCCEEDED -> false;
        };
    }

    private boolean cancelProviderPaymentAndExpire(PaymentExpirationCandidate candidate) {
        ProviderPaymentSnapshot cancelledSnapshot = paymentGateway.cancelPaymentIntent(candidate.providerPaymentId());

        validateProviderIdentity(candidate, cancelledSnapshot);

        if (cancelledSnapshot.status() != ProviderPaymentStatus.CANCELLED) {
            return false;
        }

        return paymentExpirationPersistenceService.expireIfStillEligible(candidate);
    }

    private void validateProviderReference(PaymentExpirationCandidate candidate) {
        boolean providerMissing = candidate.provider() == null;
        boolean providerPaymentIdMissing = candidate.providerPaymentId() == null;

        if (providerMissing != providerPaymentIdMissing || (!providerPaymentIdMissing && candidate.providerPaymentId().isBlank())) {
            throw new InvalidOperationException("Payment expiration candidate has an invalid provider reference");
        }
    }

    private void validateProviderIdentity(PaymentExpirationCandidate candidate, ProviderPaymentSnapshot snapshot) {
        if (snapshot.provider() != candidate.provider()) {
            throw new InvalidOperationException("Payment provider does not match the expiration candidate");
        }

        if (!Objects.equals(snapshot.providerPaymentId(), candidate.providerPaymentId())) {
            throw new InvalidOperationException("Provider payment does not match the expiration candidate");
        }
    }
}
