package com.driftify.report.dto;

import com.driftify.report.model.enumeration.OwnerNoShowResolutionDecision;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class OwnerNoShowResolutionDTO {

    @NotNull(message = "Resolution decision is required")
    private OwnerNoShowResolutionDecision decision;

    @NotBlank(message = "Resolution details are required")
    @Size(max = 500, message = "Resolution details must not exceed 500 characters")
    private String resolutionDetails;
}
