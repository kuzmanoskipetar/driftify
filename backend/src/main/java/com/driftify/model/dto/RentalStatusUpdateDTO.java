package com.driftify.model.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Builder
public class RentalStatusUpdateDTO {
    @NotNull(message = "Status is required")
    private String status;
}
