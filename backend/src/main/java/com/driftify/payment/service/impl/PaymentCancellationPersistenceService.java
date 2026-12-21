package com.driftify.payment.service.impl;

import com.driftify.exception.InvalidOperationException;
import com.driftify.exception.ResourceNotFoundException;
import com.driftify.payment.model.Payment;
import com.driftify.payment.model.enumeration.PaymentState;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.payment.repository.PaymentRepository;
import com.driftify.payment.service.event.PaymentRefundRequestedEvent;
import com.driftify.payment.service.PaymentCancellationCandidate;
import com.driftify.payment.gateway.PaymentRefundRequest;
import com.driftify.payment.gateway.ProviderPaymentSnapshot;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class PaymentCancellationPersistenceService {

    private static final int MINOR_UNIT_SCALE = 2;

    private final PaymentRepository paymentRepository;
    private final PaymentRefundMetadataPersistenceService paymentRefundMetadataPersistenceService;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    @Transactional
    public void confirmProviderCancellation(PaymentCancellationCandidate candidate) {
        Payment payment = getPaymentForUpdate(candidate);

        if (payment.getProviderCancelledAt() == null) {
            payment.setProviderCancelledAt(LocalDateTime.now(clock));
        }
    }

    @Transactional
    public void recordProviderCancellationCheck(PaymentCancellationCandidate candidate) {
        Payment payment = getPaymentForUpdate(candidate);

        payment.setProviderCancellationCheckedAt(LocalDateTime.now(clock));
    }

    @Transactional
    public void prepareRefundForCollectedPayment(PaymentCancellationCandidate candidate, ProviderPaymentSnapshot snapshot) {
        Payment payment = getPaymentForUpdate(candidate);

        validateCollectedPayment(payment, snapshot);

        LocalDateTime paidAt = LocalDateTime.now(clock);

        payment.setStatus(PaymentState.SUCCEEDED);
        payment.setStatusUpdatedAt(paidAt);
        payment.setPaidAt(paidAt);

        PaymentRefundRequest request = paymentRefundMetadataPersistenceService.prepareRefund(payment.getId());

        eventPublisher.publishEvent(new PaymentRefundRequestedEvent(request));
    }

    private Payment getPaymentForUpdate(PaymentCancellationCandidate candidate) {
        Payment payment = paymentRepository
                .findByIdForUpdate(candidate.paymentId())
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found for provider cancellation"));

        if (payment.getStatus() != PaymentState.CANCELLED ||
                !isRentalLocallyCancelled(payment.getRental().getStatus()) ||
                payment.getProvider() != candidate.provider() ||
                !Objects.equals(payment.getProviderPaymentId(), candidate.providerPaymentId())) {
            throw new InvalidOperationException("Payment no longer matches the cancellation candidate");
        }

        return payment;
    }

    private boolean isRentalLocallyCancelled(RentalStatus rentalStatus) {
        return rentalStatus == RentalStatus.CANCELLED || rentalStatus == RentalStatus.EXPIRED;
    }

    private void validateCollectedPayment(Payment payment, ProviderPaymentSnapshot snapshot) {
        BigDecimal providerAmount = BigDecimal.valueOf(snapshot.amountInMinorUnits(), MINOR_UNIT_SCALE);
        BigDecimal receivedAmount = BigDecimal.valueOf(snapshot.receivedAmountInMinorUnits(), MINOR_UNIT_SCALE);

        if (snapshot.provider() != payment.getProvider() ||
                !Objects.equals(snapshot.providerPaymentId(), payment.getProviderPaymentId()) ||
                providerAmount.compareTo(payment.getGrossAmount()) != 0 ||
                receivedAmount.compareTo(payment.getGrossAmount()) < 0 ||
                snapshot.currency() == null ||
                !snapshot.currency().equalsIgnoreCase(payment.getCurrency().name())) {
            throw new InvalidOperationException("Collected provider payment does not match the cancelled payment");
        }
    }
}
