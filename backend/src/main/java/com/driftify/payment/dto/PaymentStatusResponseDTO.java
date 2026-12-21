package com.driftify.payment.dto;

import com.driftify.payment.model.enumeration.PaymentCurrency;
import com.driftify.payment.model.enumeration.PaymentState;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentStatusResponseDTO {

    private Long paymentId;
    private Long rentalId;
    private PaymentState status;
    private BigDecimal amount;
    private PaymentCurrency currency;
    private LocalDateTime paymentDueAt;
    private LocalDateTime paymentInitiatedAt;
    private LocalDateTime paidAt;
    private LocalDateTime cancelledAt;
    private BigDecimal refundedAmount;
    private LocalDateTime refundedAt;
}
