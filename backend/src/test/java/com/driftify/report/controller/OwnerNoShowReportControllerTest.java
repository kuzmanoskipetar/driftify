package com.driftify.report.controller;

import com.driftify.auth.security.filter.JwtFilter;
import com.driftify.user.model.User;
import com.driftify.report.dto.OwnerNoShowReportResponseDTO;
import com.driftify.report.model.enumeration.OwnerNoShowReportStatus;
import com.driftify.report.service.OwnerNoShowReportService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = OwnerNoShowReportController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = JwtFilter.class
        )
)
@AutoConfigureMockMvc(addFilters = false)
class OwnerNoShowReportControllerTest {

    private static final Long REPORT_ID = 50L;

    private static final Long RENTAL_ID = 100L;

    private static final Long USER_ID = 200L;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OwnerNoShowReportService reportService;

    @BeforeEach
    void setUpAuthentication() {
        User authenticatedUser = User.builder()
                .id(USER_ID)
                .username("drift_renter")
                .roles(List.of())
                .build();

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        authenticatedUser,
                        null,
                        authenticatedUser.getAuthorities()
                );

        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldCreateOwnerNoShowReport() throws Exception {
        OwnerNoShowReportResponseDTO response = createResponse(OwnerNoShowReportStatus.OPEN);

        when(reportService.createReport(eq(RENTAL_ID), eq(USER_ID), any()))
                .thenReturn(response);

        mockMvc.perform(post("/owner-no-show-reports/rentals/{rentalId}", RENTAL_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "details": "Owner was not at the pickup location"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string(
                        "Location",
                        "http://localhost/owner-no-show-reports/" + REPORT_ID
                ))
                .andExpect(jsonPath("$.id").value(REPORT_ID))
                .andExpect(jsonPath("$.rentalId").value(RENTAL_ID))
                .andExpect(jsonPath("$.status").value("OPEN"));

        verify(reportService).createReport(eq(RENTAL_ID), eq(USER_ID), any());
    }

    @Test
    void shouldGetAuthenticatedRentersReports() throws Exception {
        OwnerNoShowReportResponseDTO response = createResponse(OwnerNoShowReportStatus.OPEN);

        when(reportService.getMyReports(USER_ID, 0, 10))
                .thenReturn(new PageImpl<>(List.of(response)));

        mockMvc.perform(get("/owner-no-show-reports/mine"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(REPORT_ID))
                .andExpect(jsonPath("$.content[0].status").value("OPEN"));

        verify(reportService).getMyReports(USER_ID, 0, 10);
    }

    @Test
    void shouldResolveOwnerNoShowReport() throws Exception {
        OwnerNoShowReportResponseDTO response = createResponse(OwnerNoShowReportStatus.CONFIRMED);

        when(reportService.resolveReport(eq(REPORT_ID), eq(USER_ID), any()))
                .thenReturn(response);

        mockMvc.perform(patch("/owner-no-show-reports/{reportId}/resolution", REPORT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "decision": "CONFIRMED",
                                  "resolutionDetails": "Owner did not provide the car"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(REPORT_ID))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        verify(reportService).resolveReport(eq(REPORT_ID), eq(USER_ID), any());
    }

    @Test
    void shouldRejectInvalidResolutionDecision() throws Exception {
        mockMvc.perform(patch("/owner-no-show-reports/{reportId}/resolution", REPORT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "decision": "OPEN",
                                  "resolutionDetails": "Invalid decision"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.businessErrorDescription").value("Invalid enum field value"));
    }

    private OwnerNoShowReportResponseDTO createResponse(OwnerNoShowReportStatus status) {
        return OwnerNoShowReportResponseDTO.builder()
                .id(REPORT_ID)
                .rentalId(RENTAL_ID)
                .reporterId(USER_ID)
                .status(status)
                .details("Owner was not at the pickup location")
                .reportedAt(LocalDateTime.of(2026, 12, 10, 15, 0))
                .resolvedById(status == OwnerNoShowReportStatus.OPEN ? null : USER_ID)
                .resolutionDetails(status == OwnerNoShowReportStatus.OPEN
                        ? null
                        : "Owner did not provide the car")
                .resolvedAt(status == OwnerNoShowReportStatus.OPEN
                        ? null
                        : LocalDateTime.of(2026, 12, 10, 16, 0))
                .build();
    }
}
