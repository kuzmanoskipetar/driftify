package com.driftify.payment.service.impl;

import com.driftify.exception.ResourceNotFoundException;
import com.driftify.payment.model.Payment;
import com.driftify.rental.model.Rental;
import com.driftify.payment.model.enumeration.PaymentState;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.payment.repository.PaymentRepository;
import com.driftify.rental.repository.RentalRepository;
import com.driftify.rental.service.impl.RentalStatusHistoryService;
import com.driftify.car.availability.service.CarAvailabilityService;
import com.driftify.car.listing.service.CarValidationService;
import com.driftify.payment.service.PaymentExpirationCandidate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class PaymentExpirationPersistenceService {

    private final PaymentRepository paymentRepository;
    private final RentalRepository rentalRepository;
    private final CarValidationService carValidationService;
    private final CarAvailabilityService carAvailabilityService;
    private final RentalStatusHistoryService historyService;
    private final Clock clock;

    @Transactional
    public boolean expireIfStillEligible(PaymentExpirationCandidate candidate) {
        carValidationService.getCarForUpdateOrThrow(candidate.carId());

        Rental rental = rentalRepository.findByIdForStatusUpdate(candidate.rentalId())
                .orElseThrow(() -> new ResourceNotFoundException("Rental not found for payment expiration"));

        Payment payment = paymentRepository.findByIdForUpdate(candidate.paymentId())
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found for expiration"));

        LocalDateTime expiredAt = LocalDateTime.now(clock);

        if (!isStillEligible(payment, rental, candidate, expiredAt)) {
            return false;
        }

        cancelPaymentIfNecessary(payment, expiredAt);

        rental.setStatus(RentalStatus.EXPIRED);
        rental.setStatusUpdatedAt(expiredAt);

        historyService.recordSystemTransition(
                rental,
                RentalStatus.APPROVED,
                RentalStatus.EXPIRED,
                expiredAt
        );

        carAvailabilityService.unblockCarDatesInternal(
                candidate.carId(),
                rental.getStartDate(),
                rental.getEndDate()
        );

        return true;
    }

    private boolean isStillEligible(
            Payment payment,
            Rental rental,
            PaymentExpirationCandidate candidate,
            LocalDateTime expiredAt
    ) {
        return payment.getRental().getId().equals(candidate.rentalId())
                && rental.getCar().getId().equals(candidate.carId())
                && isExpirablePaymentState(payment.getStatus())
                && rental.getStatus() == RentalStatus.APPROVED
                && !payment.getPaymentDueAt().isAfter(expiredAt)
                && Objects.equals(payment.getProvider(), candidate.provider())
                && Objects.equals(payment.getProviderPaymentId(), candidate.providerPaymentId());
    }

    private boolean isExpirablePaymentState(PaymentState paymentState) {
        return paymentState == PaymentState.REQUIRES_PAYMENT || paymentState == PaymentState.CANCELLED;
    }

    private void cancelPaymentIfNecessary(Payment payment, LocalDateTime expiredAt) {
        if (payment.getStatus() == PaymentState.CANCELLED) {
            return;
        }

        payment.setStatus(PaymentState.CANCELLED);
        payment.setStatusUpdatedAt(expiredAt);
        payment.setCancelledAt(expiredAt);
    }
}
