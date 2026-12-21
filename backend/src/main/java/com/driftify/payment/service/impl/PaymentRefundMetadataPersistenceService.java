package com.driftify.payment.service.impl;

import com.driftify.exception.InvalidOperationException;
import com.driftify.exception.ResourceNotFoundException;
import com.driftify.payment.model.Payment;
import com.driftify.payment.model.PaymentRefund;
import com.driftify.payment.model.enumeration.PaymentState;
import com.driftify.payment.model.enumeration.RefundState;
import com.driftify.payment.repository.PaymentRefundRepository;
import com.driftify.payment.repository.PaymentRepository;
import com.driftify.payment.gateway.PaymentRefundRequest;
import com.driftify.payment.service.PaymentRefundReconciliationCandidate;
import com.driftify.payment.gateway.ProviderRefundSnapshot;
import com.driftify.payment.gateway.ProviderRefundStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PaymentRefundMetadataPersistenceService {

    private static final int MINOR_UNIT_SCALE = 2;

    private static final Set<RefundState> RESERVED_REFUND_STATES = Set.of(
            RefundState.REQUESTED,
            RefundState.PENDING,
            RefundState.REQUIRES_ACTION
    );

    private final PaymentRepository paymentRepository;
    private final PaymentRefundRepository paymentRefundRepository;
    private final Clock clock;

    @Transactional
    public PaymentRefundRequest prepareRefund(Long paymentId) {
        Payment payment = paymentRepository
                .findByIdForUpdate(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));

        validatePaymentCanBeRefunded(payment);

        BigDecimal refundableAmount = calculateRefundableAmount(payment);

        if (refundableAmount.signum() <= 0) {
            throw new InvalidOperationException("Payment has no refundable amount remaining");
        }

        LocalDateTime requestedAt = LocalDateTime.now(clock);

        PaymentRefund refund = paymentRefundRepository.saveAndFlush(
                PaymentRefund.builder()
                        .payment(payment)
                        .provider(payment.getProvider())
                        .status(RefundState.REQUESTED)
                        .amount(refundableAmount)
                        .currency(payment.getCurrency())
                        .statusUpdatedAt(requestedAt)
                        .build()
        );

        payment.setStatus(PaymentState.REFUND_PENDING);
        payment.setStatusUpdatedAt(requestedAt);

        return new PaymentRefundRequest(
                refund.getId(),
                payment.getId(),
                payment.getProviderPaymentId(),
                refund.getAmount(),
                refund.getCurrency()
        );
    }

    @Transactional
    public PaymentRefundRequest prepareRefundRetry(Long paymentId, Long refundId) {
        Payment payment = paymentRepository
                .findByIdForUpdate(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));

        PaymentRefund refund = paymentRefundRepository
                .findByIdForUpdate(refundId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment refund not found"));

        validateRefundCanBeRetried(payment, refund);

        return new PaymentRefundRequest(
                refund.getId(),
                payment.getId(),
                payment.getProviderPaymentId(),
                refund.getAmount(),
                refund.getCurrency()
        );
    }

    @Transactional
    public void saveProviderResult(PaymentRefundRequest request, ProviderRefundSnapshot snapshot) {
        Payment payment = paymentRepository
                .findByIdForUpdate(request.paymentId())
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));

        PaymentRefund refund = paymentRefundRepository
                .findByIdForUpdate(request.refundId())
                .orElseThrow(() -> new ResourceNotFoundException("Payment refund not found"));

        validatePreparedRefund(payment, refund, request);
        validateProviderSnapshot(payment, refund, snapshot);

        applyProviderResult(payment, refund, snapshot);
    }

    @Transactional
    public void reconcileProviderResult(PaymentRefundReconciliationCandidate candidate, ProviderRefundSnapshot snapshot) {
        Payment payment = paymentRepository
                .findByIdForUpdate(candidate.paymentId())
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));

        PaymentRefund refund = paymentRefundRepository
                .findByIdForUpdate(candidate.refundId())
                .orElseThrow(() -> new ResourceNotFoundException("Payment refund not found"));

        validateReconciliationCandidate(payment, refund, candidate);
        validateProviderSnapshot(payment, refund, snapshot);

        refund.setProviderStatusCheckedAt(LocalDateTime.now(clock));

        applyProviderResult(payment, refund, snapshot);
    }

    private void applyProviderResult(Payment payment, PaymentRefund refund, ProviderRefundSnapshot snapshot) {

        RefundState newRefundState = mapRefundState(snapshot.status());

        if (refund.getStatus() == newRefundState) {
            return;
        }

        if (isTerminalRefundState(refund.getStatus())) {
            throw new InvalidOperationException("Completed payment refund cannot change status");
        }

        if (payment.getStatus() != PaymentState.REFUND_PENDING) {
            throw new InvalidOperationException("Payment is not awaiting a refund result");
        }

        LocalDateTime statusUpdatedAt = LocalDateTime.now(clock);

        refund.setProviderRefundId(snapshot.providerRefundId());
        refund.setStatus(newRefundState);
        refund.setStatusUpdatedAt(statusUpdatedAt);

        if (isTerminalRefundState(newRefundState)) {
            refund.setCompletedAt(statusUpdatedAt);
        }

        updatePaymentForRefundResult(payment, refund, newRefundState, statusUpdatedAt);
    }

    private void validateReconciliationCandidate(Payment payment, PaymentRefund refund, PaymentRefundReconciliationCandidate candidate) {
        if (!refund.getPayment().getId().equals(payment.getId()) ||
                !Objects.equals(refund.getProviderRefundId(), candidate.providerRefundId())) {
            throw new InvalidOperationException("Payment refund reconciliation candidate no longer matches persisted data");
        }

        boolean reconcilableStatus = refund.getStatus() == RefundState.PENDING ||
                refund.getStatus() == RefundState.REQUIRES_ACTION;

        if (!reconcilableStatus || payment.getStatus() != PaymentState.REFUND_PENDING) {
            throw new InvalidOperationException("Payment refund no longer requires reconciliation");
        }
    }

    private void validatePaymentCanBeRefunded(Payment payment) {
        boolean refundablePaymentState = payment.getStatus() == PaymentState.SUCCEEDED ||
                payment.getStatus() == PaymentState.PARTIALLY_REFUNDED;

        if (!refundablePaymentState) {
            throw new InvalidOperationException("Only a successful payment can be refunded");
        }

        if (payment.getProvider() == null || payment.getProviderPaymentId() == null ||
                payment.getProviderPaymentId().isBlank()) {
            throw new InvalidOperationException("Payment is not linked to a payment provider");
        }
    }

    private BigDecimal calculateRefundableAmount(Payment payment) {
        BigDecimal reservedRefundAmount = paymentRefundRepository.calculateRefundAmountByStatuses(
                payment.getId(),
                RESERVED_REFUND_STATES
        );

        return payment.getGrossAmount()
                .subtract(payment.getRefundedAmount())
                .subtract(reservedRefundAmount);
    }

    private void validatePreparedRefund(Payment payment, PaymentRefund refund, PaymentRefundRequest request) {
        if (!refund.getPayment().getId().equals(payment.getId()) || !refund.getId().equals(request.refundId())) {
            throw new InvalidOperationException("Payment refund does not belong to the expected payment");
        }

        if (payment.getProvider() != refund.getProvider() ||
                !Objects.equals(payment.getProviderPaymentId(), request.providerPaymentId()) ||
                refund.getAmount().compareTo(request.amount()) != 0 ||
                refund.getCurrency() != request.currency()) {
            throw new InvalidOperationException("Payment refund request no longer matches persisted data");
        }
    }

    private void validateRefundCanBeRetried(Payment payment, PaymentRefund refund) {
        if (!refund.getPayment().getId().equals(payment.getId())) {
            throw new InvalidOperationException("Payment refund does not belong to the expected payment");
        }

        if (payment.getStatus() != PaymentState.REFUND_PENDING) {
            throw new InvalidOperationException("Payment is not awaiting a refund result");
        }

        if (refund.getStatus() != RefundState.REQUESTED) {
            throw new InvalidOperationException("Only a requested payment refund can be retried");
        }

        if (refund.getProviderRefundId() != null) {
            throw new InvalidOperationException("Payment refund is already linked to a provider refund");
        }

        if (payment.getProvider() != refund.getProvider() || payment.getProviderPaymentId() == null ||
                payment.getProviderPaymentId().isBlank()) {
            throw new InvalidOperationException("Payment refund has an invalid provider reference");
        }
    }

    private void validateProviderSnapshot(Payment payment, PaymentRefund refund, ProviderRefundSnapshot snapshot) {
        if (snapshot.provider() != refund.getProvider() || !Objects.equals(payment.getProviderPaymentId(), snapshot.providerPaymentId())) {
            throw new InvalidOperationException("Payment provider returned a refund for an unexpected payment");
        }

        if (snapshot.providerRefundId() == null || snapshot.providerRefundId().isBlank()) {
            throw new InvalidOperationException("Payment provider returned an invalid refund reference");
        }

        if (refund.getProviderRefundId() != null && !refund.getProviderRefundId().equals(snapshot.providerRefundId())) {
            throw new InvalidOperationException("Payment refund is already linked to another provider refund");
        }

        BigDecimal providerAmount = BigDecimal.valueOf(snapshot.amountInMinorUnits(), MINOR_UNIT_SCALE);

        if (providerAmount.compareTo(refund.getAmount()) != 0 || snapshot.currency() == null ||
                !snapshot.currency().equalsIgnoreCase(refund.getCurrency().name())) {
            throw new InvalidOperationException("Payment provider returned unexpected refund details");
        }
    }

    private RefundState mapRefundState(ProviderRefundStatus providerStatus) {
        if (providerStatus == null) {
            throw new InvalidOperationException("Payment provider returned an invalid refund status");
        }

        return switch (providerStatus) {
            case PENDING -> RefundState.PENDING;
            case REQUIRES_ACTION -> RefundState.REQUIRES_ACTION;
            case SUCCEEDED -> RefundState.SUCCEEDED;
            case FAILED -> RefundState.FAILED;
            case CANCELLED -> RefundState.CANCELLED;
        };
    }

    private boolean isTerminalRefundState(RefundState refundState) {
        return refundState == RefundState.SUCCEEDED ||
                refundState == RefundState.FAILED ||
                refundState == RefundState.CANCELLED;
    }

    private void updatePaymentForRefundResult(
            Payment payment,
            PaymentRefund refund,
            RefundState refundState,
            LocalDateTime statusUpdatedAt
    ) {
        if (refundState == RefundState.SUCCEEDED) {
            applySuccessfulRefund(payment, refund, statusUpdatedAt);
            return;
        }

        if (refundState == RefundState.FAILED || refundState == RefundState.CANCELLED) {
            restorePaymentState(payment, statusUpdatedAt);
        }
    }

    private void applySuccessfulRefund(Payment payment, PaymentRefund refund, LocalDateTime statusUpdatedAt) {
        BigDecimal updatedRefundedAmount = payment.getRefundedAmount().add(refund.getAmount());

        if (updatedRefundedAmount.compareTo(payment.getGrossAmount()) > 0) {
            throw new InvalidOperationException("Refunded amount cannot exceed the payment amount");
        }

        PaymentState newPaymentState = updatedRefundedAmount.compareTo(payment.getGrossAmount()) == 0
                ? PaymentState.REFUNDED
                : PaymentState.PARTIALLY_REFUNDED;

        payment.setRefundedAmount(updatedRefundedAmount);
        payment.setRefundedAt(statusUpdatedAt);
        changePaymentState(payment, newPaymentState, statusUpdatedAt);
    }

    private void restorePaymentState(Payment payment, LocalDateTime statusUpdatedAt) {
        PaymentState restoredState = payment.getRefundedAmount().signum() == 0
                ? PaymentState.SUCCEEDED
                : PaymentState.PARTIALLY_REFUNDED;

        changePaymentState(payment, restoredState, statusUpdatedAt);
    }

    private void changePaymentState(Payment payment, PaymentState newPaymentState, LocalDateTime statusUpdatedAt) {
        if (payment.getStatus() == newPaymentState) {
            return;
        }

        payment.setStatus(newPaymentState);
        payment.setStatusUpdatedAt(statusUpdatedAt);
    }
}
