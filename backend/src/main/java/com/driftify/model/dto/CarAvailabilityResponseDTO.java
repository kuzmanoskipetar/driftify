package com.driftify.model.dto;

import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CarAvailabilityResponseDTO {
    private Long id;
    private Long carId;
    private LocalDate unavailableDate;
    private String reason;
    private LocalDateTime createdAt;
}
