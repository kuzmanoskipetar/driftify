package com.driftify.service;

import com.driftify.model.dto.OwnerNoShowReportRequestDTO;
import com.driftify.model.dto.OwnerNoShowReportResponseDTO;
import com.driftify.model.dto.OwnerNoShowResolutionDTO;
import com.driftify.model.enumeration.OwnerNoShowReportStatus;
import org.springframework.data.domain.Page;

public interface OwnerNoShowReportService {

    OwnerNoShowReportResponseDTO createReport(Long rentalId, Long reporterId, OwnerNoShowReportRequestDTO request);

    Page<OwnerNoShowReportResponseDTO> getMyReports(Long reporterId, int page, int size);

    OwnerNoShowReportResponseDTO getMyReport(Long reportId, Long reporterId);

    Page<OwnerNoShowReportResponseDTO> getReports(OwnerNoShowReportStatus status, int page, int size);

    OwnerNoShowReportResponseDTO resolveReport(Long reportId, Long adminId, OwnerNoShowResolutionDTO resolution);
}
