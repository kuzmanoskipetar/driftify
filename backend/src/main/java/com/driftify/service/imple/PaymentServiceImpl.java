package com.driftify.service.imple;

import com.driftify.config.PaymentProperties;
import com.driftify.exception.DuplicateResourceException;
import com.driftify.exception.InvalidOperationException;
import com.driftify.model.Payment;
import com.driftify.model.Rental;
import com.driftify.model.enumeration.PaymentState;
import com.driftify.model.enumeration.RentalStatus;
import com.driftify.repository.PaymentRepository;
import com.driftify.service.PaymentService;
import lombok.RequiredArgsConstructor;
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
    public void cancelUnpaidPaymentForRental(Long rentalId, LocalDateTime cancelledAt) {
        paymentRepository.findByRentalId(rentalId)
                .ifPresent(payment -> cancelUnpaidPayment(payment, cancelledAt));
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
    }
}
