package com.driftify.car.availability.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class CarAvailabilityBlockResponseDTO {

    @Schema(description = "Availability records created for the blocked dates")
    private List<CarAvailabilityResponseDTO> blockedDates;

    @Schema(
            description = "Number of pending rental requests changed to unavailable by this operation",
            example = "3"
    )
    private int affectedPendingRequestCount;
}
