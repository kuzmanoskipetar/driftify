package com.driftify.payment.service;

import com.driftify.rental.model.Rental;

import java.time.LocalDateTime;

public interface PaymentService {

    void createPaymentForApprovedRental(Rental rental);

    void handlePaymentForRentalCancellation(Long rentalId, LocalDateTime cancelledAt);

    void verifyRentalIsPaid(Long rentalId);
}
