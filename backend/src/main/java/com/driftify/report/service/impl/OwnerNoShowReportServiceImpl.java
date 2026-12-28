package com.driftify.report.service.impl;

import com.driftify.car.availability.service.CarAvailabilityService;
import com.driftify.car.listing.service.CarValidationService;
import com.driftify.exception.DuplicateResourceException;
import com.driftify.exception.InvalidOperationException;
import com.driftify.exception.ResourceNotFoundException;
import com.driftify.rental.exception.RentalNotFoundException;
import com.driftify.rental.exception.UnauthorizedRentalAccessException;
import com.driftify.report.model.OwnerNoShowReport;
import com.driftify.rental.model.Rental;
import com.driftify.user.model.User;
import com.driftify.report.dto.OwnerNoShowReportRequestDTO;
import com.driftify.report.dto.OwnerNoShowReportResponseDTO;
import com.driftify.report.dto.OwnerNoShowResolutionDTO;
import com.driftify.report.model.enumeration.OwnerNoShowReportStatus;
import com.driftify.report.model.enumeration.OwnerNoShowResolutionDecision;
import com.driftify.rental.model.enumeration.RentalCancellationReason;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.report.repository.OwnerNoShowReportRepository;
import com.driftify.rental.repository.RentalRepository;
import com.driftify.report.service.OwnerNoShowReportService;
import com.driftify.payment.service.PaymentService;
import com.driftify.user.service.UserValidationService;
import com.driftify.rental.service.impl.RentalStatusHistoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional
public class OwnerNoShowReportServiceImpl implements OwnerNoShowReportService {

    private final OwnerNoShowReportRepository reportRepository;
    private final RentalRepository rentalRepository;
    private final CarValidationService carValidationService;
    private final UserValidationService userValidationService;
    private final PaymentService paymentService;
    private final CarAvailabilityService availabilityService;
    private final RentalStatusHistoryService historyService;
    private final Clock clock;

    @Override
    public OwnerNoShowReportResponseDTO createReport(Long rentalId, Long reporterId, OwnerNoShowReportRequestDTO request) {
        User reporter = userValidationService.getUserOrThrow(reporterId);
        Rental rental = rentalRepository.findByIdForStatusUpdate(rentalId)
                .orElseThrow(() -> new RentalNotFoundException("Rental not found"));

        validateReportCreation(rental, reporterId);

        if (reportRepository.existsByRentalId(rentalId)) {
            throw new DuplicateResourceException("This rental already has an owner no-show report");
        }

        OwnerNoShowReport report = OwnerNoShowReport.builder()
                .rental(rental)
                .reporter(reporter)
                .status(OwnerNoShowReportStatus.OPEN)
                .details(request.getDetails().strip())
                .reportedAt(LocalDateTime.now(clock))
                .build();

        return mapToResponse(reportRepository.save(report));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OwnerNoShowReportResponseDTO> getMyReports(Long reporterId, int page, int size) {
        userValidationService.verifyUserExists(reporterId);

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Order.desc("reportedAt"), Sort.Order.desc("id"))
        );

        return reportRepository.findByReporterId(reporterId, pageable)
                .map(this::mapToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public OwnerNoShowReportResponseDTO getMyReport(Long reportId, Long reporterId) {
        OwnerNoShowReport report = reportRepository.findByIdAndReporterId(reportId, reporterId)
                .orElseThrow(() -> new ResourceNotFoundException("Owner no-show report not found"));

        return mapToResponse(report);
    }

    @Override
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public Page<OwnerNoShowReportResponseDTO> getReports(OwnerNoShowReportStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Order.asc("reportedAt"), Sort.Order.asc("id"))
        );

        return reportRepository.findByStatus(status, pageable)
                .map(this::mapToResponse);
    }

    @Override
    @PreAuthorize("hasRole('ADMIN') and #adminId == authentication.principal.id")
    public OwnerNoShowReportResponseDTO resolveReport(Long reportId, Long adminId, OwnerNoShowResolutionDTO resolution) {
        if (resolution.getDecision() == OwnerNoShowResolutionDecision.CONFIRMED) {
            return confirmReport(reportId, adminId, resolution.getResolutionDetails());
        }

        return rejectReport(reportId, adminId, resolution.getResolutionDetails());
    }

    private OwnerNoShowReportResponseDTO confirmReport(Long reportId, Long adminId, String resolutionDetails) {
        Long rentalId = reportRepository.findRentalIdById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Owner no-show report not found"));

        Long carId = rentalRepository.findCarIdByRentalId(rentalId)
                .orElseThrow(() -> new RentalNotFoundException("Rental not found"));

        carValidationService.getCarForUpdateOrThrow(carId);

        Rental rental = rentalRepository.findByIdForStatusUpdate(rentalId)
                .orElseThrow(() -> new RentalNotFoundException("Rental not found"));

        OwnerNoShowReport report = findReportForUpdateOrThrow(reportId);
        User admin = userValidationService.getUserOrThrow(adminId);

        validateOpenReport(report);

        if (rental.getStatus() != RentalStatus.APPROVED) {
            throw new InvalidOperationException("Only an approved rental can be confirmed as an owner no-show");
        }

        paymentService.verifyRentalIsPaid(rental.getId());

        LocalDateTime resolvedAt = LocalDateTime.now(clock);

        rental.setStatus(RentalStatus.OWNER_NO_SHOW);
        rental.setStatusUpdatedAt(resolvedAt);

        paymentService.handlePaymentForRentalCancellation(rental.getId(), resolvedAt);
        availabilityService.unblockCarDatesInternal(
                rental.getCar().getId(),
                rental.getStartDate(),
                rental.getEndDate()
        );

        historyService.recordUserTransition(
                rental,
                RentalStatus.APPROVED,
                RentalStatus.OWNER_NO_SHOW,
                admin,
                RentalCancellationReason.OWNER_NO_SHOW,
                normalizeDetails(resolutionDetails),
                resolvedAt
        );

        resolveReport(report, admin, OwnerNoShowReportStatus.CONFIRMED, resolutionDetails, resolvedAt);

        return mapToResponse(report);
    }

    private OwnerNoShowReportResponseDTO rejectReport(Long reportId, Long adminId, String resolutionDetails) {
        OwnerNoShowReport report = findReportForUpdateOrThrow(reportId);
        User admin = userValidationService.getUserOrThrow(adminId);

        validateOpenReport(report);

        resolveReport(
                report,
                admin,
                OwnerNoShowReportStatus.REJECTED,
                resolutionDetails,
                LocalDateTime.now(clock)
        );

        return mapToResponse(report);
    }

    private void validateReportCreation(Rental rental, Long reporterId) {
        if (!rental.getRenter().getId().equals(reporterId)) {
            throw new UnauthorizedRentalAccessException("Only the rental's renter can report an owner no-show");
        }

        if (rental.getStatus() != RentalStatus.APPROVED) {
            throw new InvalidOperationException("Only an approved rental can be reported as an owner no-show");
        }

        LocalDateTime now = LocalDateTime.now(clock);

        if (now.isBefore(rental.getScheduledPickupAt())) {
            throw new InvalidOperationException("The owner cannot be reported before the scheduled pickup time");
        }

        if (!now.isBefore(rental.getScheduledReturnAt())) {
            throw new InvalidOperationException("The owner no-show reporting window has closed");
        }

        paymentService.verifyRentalIsPaid(rental.getId());
    }

    private void validateOpenReport(OwnerNoShowReport report) {
        if (report.getStatus() != OwnerNoShowReportStatus.OPEN) {
            throw new InvalidOperationException("Owner no-show report has already been resolved");
        }
    }

    private OwnerNoShowReport findReportForUpdateOrThrow(Long reportId) {
        return reportRepository.findByIdForUpdate(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Owner no-show report not found"));
    }

    private void resolveReport(
            OwnerNoShowReport report,
            User admin,
            OwnerNoShowReportStatus status,
            String resolutionDetails,
            LocalDateTime resolvedAt
    ) {
        report.setStatus(status);
        report.setResolvedBy(admin);
        report.setResolutionDetails(normalizeDetails(resolutionDetails));
        report.setResolvedAt(resolvedAt);
    }

    private String normalizeDetails(String details) {
        return details.strip();
    }

    private OwnerNoShowReportResponseDTO mapToResponse(OwnerNoShowReport report) {
        Long resolvedById = report.getResolvedBy() == null
                ? null
                : report.getResolvedBy().getId();

        return OwnerNoShowReportResponseDTO.builder()
                .id(report.getId())
                .rentalId(report.getRental().getId())
                .reporterId(report.getReporter().getId())
                .status(report.getStatus())
                .details(report.getDetails())
                .reportedAt(report.getReportedAt())
                .resolvedById(resolvedById)
                .resolutionDetails(report.getResolutionDetails())
                .resolvedAt(report.getResolvedAt())
                .build();
    }
}
