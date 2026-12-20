package com.driftify.rental.dto;

import com.driftify.rental.model.enumeration.RentalCancellationReason;
import com.driftify.rental.model.enumeration.RentalStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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

    @Schema(
            description = "Required when status is CANCELLED and rejected for every other status",
            example = "CHANGE_OF_PLANS"
    )
    private RentalCancellationReason cancellationReason;

    @Schema(
            description = "Optional cancellation explanation, accepted only when status is CANCELLED",
            example = "My travel plans changed"
    )
    @Size(max = 500, message = "Cancellation details must not exceed 500 characters")
    private String cancellationDetails;
}
