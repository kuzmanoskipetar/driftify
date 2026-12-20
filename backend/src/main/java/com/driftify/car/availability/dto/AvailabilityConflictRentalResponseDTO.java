package com.driftify.car.availability.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Builder
@AllArgsConstructor
@Schema(description = "Pending rental request affected by a proposed availability block")
public class AvailabilityConflictRentalResponseDTO {

    private Long rentalId;

    private Long renterId;

    private String renterName;

    private String renterProfilePictureUrl;

    private LocalDate startDate;

    private LocalDate endDate;

    private Long totalDays;

    private BigDecimal totalPrice;

    private LocalDateTime requestedAt;
}
