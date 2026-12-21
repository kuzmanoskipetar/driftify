package com.driftify.payment.dto;

import com.driftify.payment.model.enumeration.PaymentCurrency;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentIntentResponseDTO {
    private Long paymentId;
    private Long rentalId;
    private BigDecimal amount;
    private PaymentCurrency currency;
    private LocalDateTime paymentDueAt;
    private String clientSecret;
}