package com.driftify.payment.service;

import com.driftify.payment.dto.PaymentIntentResponseDTO;

public interface PaymentInitiationService {

    PaymentIntentResponseDTO initiatePayment(Long rentalId, Long userId);
}