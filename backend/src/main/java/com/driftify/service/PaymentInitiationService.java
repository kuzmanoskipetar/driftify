package com.driftify.service;

import com.driftify.payment.dto.PaymentIntentResponseDTO;

public interface PaymentInitiationService {

    PaymentIntentResponseDTO initiatePayment(Long rentalId, Long userId);
}