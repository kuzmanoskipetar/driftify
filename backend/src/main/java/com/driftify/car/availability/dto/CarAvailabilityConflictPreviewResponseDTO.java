package com.driftify.car.availability.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;

@Getter
@Builder
public class CarAvailabilityConflictPreviewResponseDTO {

    @Schema(
            description = "Identifier of the car whose availability change was previewed",
            example = "42"
    )
    private Long carId;

    @Schema(
            description = "Inclusive first date of the previewed block",
            example = "2026-11-12"
    )
    private LocalDate startDate;

    @Schema(
            description = "Exclusive end of the previewed block",
            example = "2026-11-15"
    )
    private LocalDate endDate;

    @Schema(
            description = "Number of pending rental requests that would become unavailable",
            example = "2"
    )
    private long affectedPendingRequestCount;
}
