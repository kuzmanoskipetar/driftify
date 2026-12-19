package com.driftify.report.dto;

import com.driftify.report.model.enumeration.OwnerNoShowReportStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OwnerNoShowReportResponseDTO {
    private Long id;
    private Long rentalId;
    private Long reporterId;
    private OwnerNoShowReportStatus status;
    private String details;
    private LocalDateTime reportedAt;
    private Long resolvedById;
    private String resolutionDetails;
    private LocalDateTime resolvedAt;
}
