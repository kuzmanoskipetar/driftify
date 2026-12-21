package com.driftify.rental.dto;

import com.driftify.payment.model.enumeration.PaymentStatus;
import com.driftify.rental.model.enumeration.RentalStatus;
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
    private LocalDateTime scheduledPickupAt;
    private LocalDateTime scheduledReturnAt;
    private RentalStatus status;
    private BigDecimal dailyRate;
    private Long totalDays;
    private BigDecimal totalPrice;
    private PaymentStatus paymentStatus;
    private LocalDateTime createdAt;
    private LocalDateTime statusUpdatedAt;
    private LocalDateTime pickedUpAt;
    private LocalDateTime returnedAt;
    private LocalDateTime completedAt;
}
