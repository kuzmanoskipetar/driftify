package com.driftify.report.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class OwnerNoShowReportRequestDTO {

    @NotBlank(message = "Report details are required")
    @Size(max = 500, message = "Report details must not exceed 500 characters")
    private String details;
}
