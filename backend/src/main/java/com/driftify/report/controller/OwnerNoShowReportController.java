package com.driftify.report.controller;

import com.driftify.user.model.User;
import com.driftify.report.dto.OwnerNoShowReportRequestDTO;
import com.driftify.report.dto.OwnerNoShowReportResponseDTO;
import com.driftify.report.dto.OwnerNoShowResolutionDTO;
import com.driftify.report.model.enumeration.OwnerNoShowReportStatus;
import com.driftify.report.service.OwnerNoShowReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

import static com.driftify.config.OpenApiConfig.BEARER_AUTH_SCHEME;

@RestController
@RequestMapping("/owner-no-show-reports")
@RequiredArgsConstructor
@Validated
@Tag(
        name = "Owner no-show reports",
        description = "Renter reporting and administrative resolution of owner no-show incidents."
)
@SecurityRequirement(name = BEARER_AUTH_SCHEME)
public class OwnerNoShowReportController {

    private final OwnerNoShowReportService reportService;

    @Operation(summary = "Report an owner no-show")
    @PostMapping("/rentals/{rentalId}")
    public ResponseEntity<OwnerNoShowReportResponseDTO> createReport(
            @PathVariable Long rentalId,
            @RequestBody @Valid OwnerNoShowReportRequestDTO request,
            @AuthenticationPrincipal User user
    ) {
        OwnerNoShowReportResponseDTO createdReport = reportService.createReport(
                rentalId,
                user.getId(),
                request
        );

        URI location = ServletUriComponentsBuilder
                .fromCurrentContextPath()
                .path("/owner-no-show-reports/{reportId}")
                .buildAndExpand(createdReport.getId())
                .toUri();

        return ResponseEntity.created(location).body(createdReport);
    }

    @Operation(summary = "Get my owner no-show reports")
    @GetMapping("/mine")
    public ResponseEntity<Page<OwnerNoShowReportResponseDTO>> getMyReports(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Page must be zero or greater")
            int page,
            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "Page size must be at least 1")
            @Max(value = 100, message = "Page size must not exceed 100")
            int size
    ) {
        return ResponseEntity.ok(reportService.getMyReports(user.getId(), page, size));
    }

    @Operation(summary = "Get one of my owner no-show reports")
    @GetMapping("/{reportId}")
    public ResponseEntity<OwnerNoShowReportResponseDTO> getMyReport(
            @PathVariable Long reportId,
            @AuthenticationPrincipal User user
    ) {
        return ResponseEntity.ok(reportService.getMyReport(reportId, user.getId()));
    }

    @Operation(summary = "Get owner no-show reports for administration")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public ResponseEntity<Page<OwnerNoShowReportResponseDTO>> getReports(
            @RequestParam(defaultValue = "OPEN") OwnerNoShowReportStatus status,
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Page must be zero or greater")
            int page,
            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "Page size must be at least 1")
            @Max(value = 100, message = "Page size must not exceed 100")
            int size
    ) {
        return ResponseEntity.ok(reportService.getReports(status, page, size));
    }

    @Operation(summary = "Resolve an owner no-show report")
    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/{reportId}/resolution")
    public ResponseEntity<OwnerNoShowReportResponseDTO> resolveReport(
            @PathVariable Long reportId,
            @RequestBody @Valid OwnerNoShowResolutionDTO resolution,
            @AuthenticationPrincipal User user
    ) {
        return ResponseEntity.ok(reportService.resolveReport(reportId, user.getId(), resolution));
    }
}