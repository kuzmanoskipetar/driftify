package com.driftify.car.availability.dto;

import com.driftify.car.availability.model.enumeration.UnavailabilityReason;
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
    private UnavailabilityReason reason;
    private LocalDateTime createdAt;
}
