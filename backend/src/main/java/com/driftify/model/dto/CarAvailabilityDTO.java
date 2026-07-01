package com.driftify.model.dto;

import lombok.*;

import java.time.LocalDate;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CarAvailabilityDTO {
    private LocalDate unavailableDate;
    private String reason;
}
