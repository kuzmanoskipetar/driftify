package com.driftify.service.imple;

import com.driftify.exception.InvalidOperationException;
import com.driftify.exception.ResourceNotFoundException;
import com.driftify.model.Payment;
import com.driftify.model.PaymentRefund;
import com.driftify.model.enumeration.PaymentState;
import com.driftify.model.enumeration.RefundState;
import com.driftify.repository.PaymentRefundRepository;
import com.driftify.repository.PaymentRepository;
import com.driftify.service.payment.PaymentRefundRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PaymentRefundMetadataPersistenceService {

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
}
