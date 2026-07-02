package com.driftify.model.dto;

import com.driftify.model.enumeration.RentalStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Builder
public class RentalStatusUpdateDTO {
    @NotNull(message = "Status is required")
    private RentalStatus status;
}
