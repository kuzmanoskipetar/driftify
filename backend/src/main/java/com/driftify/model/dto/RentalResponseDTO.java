package com.driftify.model.dto;

import com.driftify.model.enumeration.PaymentStatus;
import com.driftify.model.enumeration.RentalStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RentalResponseDTO {
    private Long id;
    private Long carId;
    private Long renterId;
    private LocalDate startDate;
    private LocalDate endDate;
    private RentalStatus status;
    private BigDecimal dailyRate;
    private Integer totalDays;
    private BigDecimal totalPrice;
    private PaymentStatus paymentStatus;
    private LocalDateTime createdAt;
}