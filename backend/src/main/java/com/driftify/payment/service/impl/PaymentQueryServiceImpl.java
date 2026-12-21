package com.driftify.payment.service.impl;

import com.driftify.exception.ResourceNotFoundException;
import com.driftify.exception.UnauthorizedOperationException;
import com.driftify.payment.model.Payment;
import com.driftify.rental.model.Rental;
import com.driftify.payment.dto.PaymentStatusResponseDTO;
import com.driftify.payment.repository.PaymentRepository;
import com.driftify.payment.service.PaymentQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PaymentQueryServiceImpl implements PaymentQueryService {

    private final PaymentRepository paymentRepository;

    @Override
    @Transactional(readOnly = true)
    public PaymentStatusResponseDTO getPaymentStatus(Long rentalId, Long userId) {
        Payment payment = paymentRepository.findByRentalId(rentalId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found for rental"));

        validateParticipant(payment.getRental(), userId);

        return mapToResponse(payment);
    }

    private void validateParticipant(Rental rental, Long userId) {
        boolean renter = rental.getRenter().getId().equals(userId);
        boolean owner = rental.getCar().getOwner().getId().equals(userId);

        if (!renter && !owner) {
            throw new UnauthorizedOperationException("You are not authorized to view this payment");
        }
    }

    private PaymentStatusResponseDTO mapToResponse(Payment payment) {
        return PaymentStatusResponseDTO.builder()
                .paymentId(payment.getId())
                .rentalId(payment.getRental().getId())
                .status(payment.getStatus())
                .amount(payment.getGrossAmount())
                .currency(payment.getCurrency())
                .paymentDueAt(payment.getPaymentDueAt())
                .paymentInitiatedAt(payment.getPaymentInitiatedAt())
                .paidAt(payment.getPaidAt())
                .cancelledAt(payment.getCancelledAt())
                .refundedAmount(payment.getRefundedAmount())
                .refundedAt(payment.getRefundedAt())
                .build();
    }
}
