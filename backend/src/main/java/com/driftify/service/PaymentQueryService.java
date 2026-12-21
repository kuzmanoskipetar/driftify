package com.driftify.service;

import com.driftify.payment.dto.PaymentStatusResponseDTO;

public interface PaymentQueryService {

    PaymentStatusResponseDTO getPaymentStatus(Long rentalId, Long userId);
}
