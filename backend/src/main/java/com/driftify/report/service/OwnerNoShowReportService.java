package com.driftify.report.service;

import com.driftify.report.dto.OwnerNoShowReportRequestDTO;
import com.driftify.report.dto.OwnerNoShowReportResponseDTO;
import com.driftify.report.dto.OwnerNoShowResolutionDTO;
import com.driftify.report.model.enumeration.OwnerNoShowReportStatus;
import org.springframework.data.domain.Page;

public interface OwnerNoShowReportService {

    OwnerNoShowReportResponseDTO createReport(Long rentalId, Long reporterId, OwnerNoShowReportRequestDTO request);

    Page<OwnerNoShowReportResponseDTO> getMyReports(Long reporterId, int page, int size);

    OwnerNoShowReportResponseDTO getMyReport(Long reportId, Long reporterId);

    Page<OwnerNoShowReportResponseDTO> getReports(OwnerNoShowReportStatus status, int page, int size);

    OwnerNoShowReportResponseDTO resolveReport(Long reportId, Long adminId, OwnerNoShowResolutionDTO resolution);
}
