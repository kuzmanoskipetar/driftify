package com.driftify.service;

import com.driftify.model.Rental;

import java.time.LocalDateTime;

public interface PaymentService {

    void createPaymentForApprovedRental(Rental rental);

    void handlePaymentForRentalCancellation(Long rentalId, LocalDateTime cancelledAt);

    void verifyRentalIsPaid(Long rentalId);
}
