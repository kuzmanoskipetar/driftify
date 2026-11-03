package com.driftify.service;

import com.driftify.model.dto.PaymentIntentResponseDTO;

public interface PaymentInitiationService {

    PaymentIntentResponseDTO initiatePayment(Long rentalId, Long userId);
}