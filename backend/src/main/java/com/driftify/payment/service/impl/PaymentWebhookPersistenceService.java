package com.driftify.payment.service.impl;

import com.driftify.exception.InvalidOperationException;
import com.driftify.exception.ResourceNotFoundException;
import com.driftify.payment.model.Payment;
import com.driftify.payment.model.ProcessedPaymentWebhookEvent;
import com.driftify.payment.model.enumeration.PaymentState;
import com.driftify.payment.repository.PaymentRepository;
import com.driftify.payment.repository.ProcessedPaymentWebhookEventRepository;
import com.driftify.payment.gateway.PaymentWebhookEvent;
import com.driftify.payment.gateway.ProviderPaymentSnapshot;
import com.driftify.payment.gateway.ProviderPaymentStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class PaymentWebhookPersistenceService {

    private static final int MINOR_UNIT_SCALE = 2;

    private final PaymentRepository paymentRepository;
    private final ProcessedPaymentWebhookEventRepository processedEventRepository;
    private final Clock clock;

    @Transactional
    public void processPaymentUpdate(PaymentWebhookEvent event, ProviderPaymentSnapshot snapshot) {
        if (isAlreadyProcessed(event)) {
            return;
        }

        Payment payment = paymentRepository
                .findByProviderReferenceForWebhookUpdate(event.provider(), event.providerPaymentId())
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found for provider reference"));

        if (isAlreadyProcessed(event)) {
            return;
        }

        validateProviderData(payment, event, snapshot);
        applyProviderState(payment, snapshot);
        saveProcessedEvent(payment, event);
    }

    private boolean isAlreadyProcessed(PaymentWebhookEvent event) {
        return processedEventRepository.existsByProviderAndProviderEventId(event.provider(), event.eventId());
    }

    private void validateProviderData(Payment payment, PaymentWebhookEvent event, ProviderPaymentSnapshot snapshot) {
        if (snapshot.provider() != event.provider()) {
            throw new InvalidOperationException("Payment provider does not match the webhook provider");
        }

        if (!snapshot.providerPaymentId().equals(event.providerPaymentId())) {
            throw new InvalidOperationException("Provider payment does not match the webhook payment");
        }

        long expectedAmount = toMinorUnits(payment.getGrossAmount());

        if (snapshot.amountInMinorUnits() != expectedAmount) {
            throw new InvalidOperationException("Provider payment amount does not match the expected payment amount");
        }

        String expectedCurrency = payment
                .getCurrency()
                .name();

        if (!snapshot.currency().equalsIgnoreCase(expectedCurrency)) {
            throw new InvalidOperationException("Provider payment currency does not match the expected payment currency");
        }
    }

    private void applyProviderState(Payment payment, ProviderPaymentSnapshot snapshot) {
        if (isRefundState(payment.getStatus())) {
            return;
        }

        if (payment.getStatus() == PaymentState.SUCCEEDED && snapshot.status() != ProviderPaymentStatus.SUCCEEDED) {
            return;
        }

        if (payment.getStatus() == PaymentState.CANCELLED && isAwaitingPayment(snapshot.status())) {
            return;
        }

        LocalDateTime statusUpdatedAt = LocalDateTime.now(clock);

        switch (snapshot.status()) {
            case AWAITING_PAYMENT_METHOD,
                 AWAITING_CONFIRMATION,
                 AWAITING_CUSTOMER_ACTION -> markAsRequiringPayment(payment, statusUpdatedAt);

            case PROCESSING,
                 AUTHORIZED -> markAsProcessing(payment, statusUpdatedAt);

            case SUCCEEDED -> markAsSucceeded(payment, snapshot, statusUpdatedAt);

            case CANCELLED -> markAsCancelled(payment, statusUpdatedAt);
        }
    }

    private void markAsRequiringPayment(Payment payment, LocalDateTime statusUpdatedAt) {
        changePaymentState(payment, PaymentState.REQUIRES_PAYMENT, statusUpdatedAt);
    }

    private void markAsProcessing(Payment payment, LocalDateTime statusUpdatedAt) {
        changePaymentState(payment, PaymentState.PROCESSING, statusUpdatedAt);
    }

    private void markAsSucceeded(Payment payment, ProviderPaymentSnapshot snapshot, LocalDateTime statusUpdatedAt) {
        if (snapshot.receivedAmountInMinorUnits() != snapshot.amountInMinorUnits()) {
            throw new InvalidOperationException("Successful provider payment has not collected the full amount");
        }

        boolean stateChanged = changePaymentState(payment, PaymentState.SUCCEEDED, statusUpdatedAt);

        if (stateChanged && payment.getPaidAt() == null) {
            payment.setPaidAt(statusUpdatedAt);
        }
    }

    private void markAsCancelled(Payment payment, LocalDateTime statusUpdatedAt) {
        boolean stateChanged = changePaymentState(payment, PaymentState.CANCELLED, statusUpdatedAt);

        if (stateChanged && payment.getCancelledAt() == null) {
            payment.setCancelledAt(statusUpdatedAt);
        }
    }

    private boolean changePaymentState(Payment payment, PaymentState newState, LocalDateTime statusUpdatedAt) {
        if (payment.getStatus() == newState) {
            return false;
        }

        payment.setStatus(newState);
        payment.setStatusUpdatedAt(statusUpdatedAt);

        return true;
    }

    private boolean isRefundState(PaymentState status) {
        return status == PaymentState.REFUND_PENDING || status == PaymentState.PARTIALLY_REFUNDED || status == PaymentState.REFUNDED;
    }

    private boolean isAwaitingPayment(ProviderPaymentStatus status) {
        return status == ProviderPaymentStatus.AWAITING_PAYMENT_METHOD
                || status == ProviderPaymentStatus.AWAITING_CONFIRMATION
                || status == ProviderPaymentStatus.AWAITING_CUSTOMER_ACTION;
    }

    private long toMinorUnits(BigDecimal amount) {
        try {
            return amount
                    .movePointRight(MINOR_UNIT_SCALE)
                    .longValueExact();
        } catch (ArithmeticException exception) {
            throw new InvalidOperationException("Stored payment amount cannot be represented in minor units");
        }
    }

    private void saveProcessedEvent(Payment payment, PaymentWebhookEvent event) {
        ProcessedPaymentWebhookEvent processedEvent = ProcessedPaymentWebhookEvent.builder()
                .provider(event.provider())
                .providerEventId(event.eventId())
                .payment(payment)
                .processedAt(Instant.now(clock))
                .build();

        processedEventRepository.save(processedEvent);
    }
}
