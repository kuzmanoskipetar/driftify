package com.driftify.payment.service.impl;

import com.driftify.exception.InvalidOperationException;
import com.driftify.exception.ResourceNotFoundException;
import com.driftify.exception.UnauthorizedOperationException;
import com.driftify.payment.model.Payment;
import com.driftify.rental.model.Rental;
import com.driftify.payment.model.enumeration.PaymentState;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.payment.repository.PaymentRepository;
import com.driftify.payment.gateway.CreatedPaymentIntent;
import com.driftify.payment.service.PaymentIntentPreparation;
import com.driftify.payment.gateway.PaymentIntentRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class PaymentMetadataPersistenceService {

    private final PaymentRepository paymentRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PaymentIntentPreparation preparePaymentIntent(Long rentalId, Long userId) {
        Payment payment = paymentRepository
                .findByRentalId(rentalId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found for rental"));

        validatePaymentCanBeInitiated(payment, userId, LocalDateTime.now(clock));

        return new PaymentIntentPreparation(
                new PaymentIntentRequest(
                        payment.getId(),
                        payment.getRental().getId(),
                        payment.getGrossAmount(),
                        payment.getCurrency()
                ),
                payment.getProvider(),
                payment.getProviderPaymentId(),
                payment.getPaymentDueAt()
        );
    }

    @Transactional
    public void saveProviderReference(Long paymentId, Long userId, CreatedPaymentIntent createdPaymentIntent) {
        Payment payment = paymentRepository
                .findByIdForUpdate(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));

        LocalDateTime initiatedAt = LocalDateTime.now(clock);

        validatePaymentCanBeInitiated(payment, userId, initiatedAt);

        if (payment.getProviderPaymentId() != null) {
            validateExistingProviderReference(payment, createdPaymentIntent);
            return;
        }

        payment.setProvider(createdPaymentIntent.provider());
        payment.setProviderPaymentId(createdPaymentIntent.providerPaymentId());
        payment.setPaymentInitiatedAt(initiatedAt);
    }

    private void validatePaymentCanBeInitiated(Payment payment, Long userId, LocalDateTime currentTime) {
        Rental rental = payment.getRental();

        if (!rental.getRenter().getId().equals(userId)) {
            throw new UnauthorizedOperationException("Only the renter can initiate payment");
        }

        if (rental.getStatus() != RentalStatus.APPROVED) {
            throw new InvalidOperationException("Payment can only be initiated for an approved rental");
        }

        if (payment.getStatus() != PaymentState.REQUIRES_PAYMENT) {
            throw new InvalidOperationException("Payment is not awaiting payment");
        }

        if (!currentTime.isBefore(payment.getPaymentDueAt())) {
            throw new InvalidOperationException("Payment deadline has expired");
        }
    }

    private void validateExistingProviderReference(Payment payment, CreatedPaymentIntent createdPaymentIntent) {
        boolean sameProvider = payment.getProvider() == createdPaymentIntent.provider();

        boolean sameProviderPaymentId = payment.getProviderPaymentId().equals(createdPaymentIntent.providerPaymentId());

        if (!sameProvider || !sameProviderPaymentId) {
            throw new InvalidOperationException("Payment is already linked to another provider payment");
        }
    }
}
