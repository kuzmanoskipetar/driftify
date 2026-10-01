package com.driftify.model.dto;

import com.driftify.model.enumeration.RentalStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Builder
public class RentalStatusUpdateDTO {
    @Schema(
            description = "Requested user-controlled rental status",
            example = "APPROVED",
            allowableValues = {
                    "APPROVED",
                    "REJECTED",
                    "CANCELLED",
                    "PICKED_UP",
                    "RETURNED",
                    "COMPLETED"
            }
    )
    @NotNull(message = "Status is required")
    private RentalStatus status;
}
