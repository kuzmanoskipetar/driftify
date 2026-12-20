package com.driftify.rental.dto;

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
public class RentalRequestDTO {
    @Schema(
            description = "Inclusive rental pickup date",
            example = "2026-11-12"
    )
    @NotNull(message = "Start date is required")
    @FutureOrPresent(message = "Start date must be today or in the future")
    private LocalDate startDate;

    @Schema(
            description = "Exclusive rental return date; must be after startDate",
            example = "2026-11-15"
    )
    @NotNull(message = "End date is required")
    @Future(message = "End date must be in the future")
    private LocalDate endDate;

    @Schema(
            description = "Identifier of the active car to rent",
            example = "42"
    )
    @NotNull(message = "Car ID is required")
    private Long carId;
}
