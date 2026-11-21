package com.driftify.service;

import com.driftify.model.dto.PaymentStatusResponseDTO;

public interface PaymentQueryService {

    PaymentStatusResponseDTO getPaymentStatus(Long rentalId, Long userId);
}
