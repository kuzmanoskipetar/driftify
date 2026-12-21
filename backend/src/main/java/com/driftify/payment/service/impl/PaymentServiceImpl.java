package com.driftify.payment.service.impl;

import com.driftify.payment.config.PaymentProperties;
import com.driftify.exception.DuplicateResourceException;
import com.driftify.exception.InvalidOperationException;
import com.driftify.payment.model.Payment;
import com.driftify.rental.model.Rental;
import com.driftify.payment.model.enumeration.PaymentState;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.payment.repository.PaymentRepository;
import com.driftify.payment.service.PaymentService;
import com.driftify.payment.service.event.PaymentRefundRequestedEvent;
import com.driftify.payment.service.event.PaymentCancellationRequestedEvent;
import com.driftify.payment.service.PaymentCancellationCandidate;
import com.driftify.payment.gateway.PaymentRefundRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional
public class PaymentServiceImpl implements PaymentService {

    private static final int MONEY_SCALE = 2;

    private final PaymentRepository paymentRepository;
    private final PaymentProperties paymentProperties;
    private final PaymentRefundMetadataPersistenceService paymentRefundMetadataPersistenceService;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    public void createPaymentForApprovedRental(Rental rental) {
        validateRentalForPaymentCreation(rental);

        if (paymentRepository.existsByRentalId(rental.getId())) {
            throw new DuplicateResourceException("Payment already exists for this rental");
        }

        BigDecimal grossAmount = rental.getTotalPrice();
        BigDecimal platformFeeAmount = calculatePlatformFee(grossAmount);
        BigDecimal ownerAmount = grossAmount.subtract(platformFeeAmount);
        LocalDateTime approvedAt = rental.getStatusUpdatedAt();

        Payment payment = Payment.builder()
                .rental(rental)
                .status(PaymentState.REQUIRES_PAYMENT)
                .currency(paymentProperties.currency())
                .grossAmount(grossAmount)
                .platformFeeAmount(platformFeeAmount)
                .ownerAmount(ownerAmount)
                .paymentDueAt(approvedAt.plus(paymentProperties.paymentWindow()))
                .statusUpdatedAt(approvedAt)
                .build();

        paymentRepository.save(payment);
    }

    @Override
    public void handlePaymentForRentalCancellation(Long rentalId, LocalDateTime cancelledAt) {
        paymentRepository.findByRentalIdForUpdate(rentalId)
                .ifPresent(payment -> handlePaymentCancellation(payment, cancelledAt));
    }

    @Override
    @Transactional(readOnly = true)
    public void verifyRentalIsPaid(Long rentalId) {
        boolean paymentSucceeded = paymentRepository.existsByRentalIdAndStatus(rentalId, PaymentState.SUCCEEDED);

        if (!paymentSucceeded) {
            throw new InvalidOperationException("The rental cannot be picked up until payment is completed");
        }
    }

    private void validateRentalForPaymentCreation(Rental rental) {
        if (rental.getStatus() != RentalStatus.APPROVED) {
            throw new InvalidOperationException("Payment can only be created for an approved rental");
        }

        if (rental.getStatusUpdatedAt() == null) {
            throw new InvalidOperationException("Approved rental must have an approval timestamp");
        }
    }

    private BigDecimal calculatePlatformFee(BigDecimal grossAmount) {
        return grossAmount
                .multiply(paymentProperties.platformFeeRate())
                .setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    private void cancelUnpaidPayment(Payment payment, LocalDateTime cancelledAt) {
        if (payment.getStatus() == PaymentState.CANCELLED) {
            return;
        }

        if (payment.getStatus() != PaymentState.REQUIRES_PAYMENT) {
            throw new InvalidOperationException("Only a payment awaiting payment can be cancelled without a refund");
        }

        payment.setStatus(PaymentState.CANCELLED);
        payment.setStatusUpdatedAt(cancelledAt);
        payment.setCancelledAt(cancelledAt);

        if (payment.getProviderPaymentId() != null) {
            eventPublisher.publishEvent(new PaymentCancellationRequestedEvent(
                    new PaymentCancellationCandidate(
                            payment.getId(),
                            payment.getProvider(),
                            payment.getProviderPaymentId()
                    )
            ));
        }
    }

    private void handlePaymentCancellation(Payment payment, LocalDateTime cancelledAt) {
        if (payment.getStatus() == PaymentState.REQUIRES_PAYMENT || payment.getStatus() == PaymentState.CANCELLED) {
            cancelUnpaidPayment(payment, cancelledAt);
            return;
        }

        if (payment.getStatus() == PaymentState.SUCCEEDED || payment.getStatus() == PaymentState.PARTIALLY_REFUNDED) {
            PaymentRefundRequest request = paymentRefundMetadataPersistenceService.prepareRefund(payment.getId());

            eventPublisher.publishEvent(new PaymentRefundRequestedEvent(request));
            return;
        }

        if (payment.getStatus() == PaymentState.REFUND_PENDING || payment.getStatus() == PaymentState.REFUNDED) {
            return;
        }

        throw new InvalidOperationException("Payment cannot be safely cancelled in its current state");
    }
}
