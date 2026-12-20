package com.driftify.car.availability.dto;

import com.driftify.car.availability.model.enumeration.UnavailabilityReason;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@Builder
public class CarAvailabilityRequestDTO {
    @Schema(
            description = "Inclusive first unavailable date",
            example = "2026-11-12"
    )
    @NotNull(message = "Start date is required")
    @FutureOrPresent(message = "Start date must be today or in the future")
    private LocalDate startDate;

    @Schema(
            description = "Exclusive end of the unavailable date range",
            example = "2026-11-15"
    )
    @NotNull(message = "End date is required")
    @Future(message = "End date must be in the future")
    private LocalDate endDate;

    @Schema(
            description = "Owner-managed reason for blocking the dates",
            example = "MAINTENANCE",
            allowableValues = {
                    "MAINTENANCE",
                    "PERSONAL_USE",
                    "OTHER"
            }
    )
    @NotNull(message = "Reason is required")
    private UnavailabilityReason reason;
}
