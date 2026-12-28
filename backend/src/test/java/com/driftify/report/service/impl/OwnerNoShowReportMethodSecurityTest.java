package com.driftify.report.service.impl;

import com.driftify.car.availability.service.CarAvailabilityService;
import com.driftify.car.listing.service.CarValidationService;
import com.driftify.report.model.OwnerNoShowReport;
import com.driftify.rental.model.Rental;
import com.driftify.user.model.User;
import com.driftify.report.dto.OwnerNoShowReportResponseDTO;
import com.driftify.report.dto.OwnerNoShowResolutionDTO;
import com.driftify.report.model.enumeration.OwnerNoShowReportStatus;
import com.driftify.report.model.enumeration.OwnerNoShowResolutionDecision;
import com.driftify.report.repository.OwnerNoShowReportRepository;
import com.driftify.report.service.OwnerNoShowReportService;
import com.driftify.rental.repository.RentalRepository;
import com.driftify.payment.service.PaymentService;
import com.driftify.rental.service.impl.RentalStatusHistoryService;
import com.driftify.user.service.UserValidationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = OwnerNoShowReportMethodSecurityTest.TestConfiguration.class)
class OwnerNoShowReportMethodSecurityTest {

    private static final Long REPORT_ID = 50L;

    private static final Long RENTAL_ID = 100L;

    private static final Long ADMIN_ID = 250L;

    private static final Long OTHER_ADMIN_ID = 300L;

    private static final LocalDateTime CURRENT_TIME = LocalDateTime.of(2026, 12, 10, 15, 0);

    @Autowired
    private OwnerNoShowReportService reportService;

    @Autowired
    private OwnerNoShowReportRepository reportRepository;

    @Autowired
    private UserValidationService userValidationService;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        reset(reportRepository, userValidationService);
    }

    @Test
    void shouldAllowAdminToResolveReportUsingOwnId() {
        User admin = createUser(ADMIN_ID);
        OwnerNoShowReport report = createOpenReport();
        OwnerNoShowResolutionDTO resolution = createRejectedResolution();
        authenticate(admin, "ROLE_ADMIN");

        when(reportRepository.findByIdForUpdate(REPORT_ID))
                .thenReturn(Optional.of(report));
        when(userValidationService.getUserOrThrow(ADMIN_ID))
                .thenReturn(admin);

        OwnerNoShowReportResponseDTO response = reportService.resolveReport(
                REPORT_ID,
                ADMIN_ID,
                resolution
        );

        assertAll(
                () -> assertEquals(OwnerNoShowReportStatus.REJECTED, response.getStatus()),
                () -> assertSame(admin, report.getResolvedBy()),
                () -> assertEquals(CURRENT_TIME, report.getResolvedAt())
        );

        verify(reportRepository).findByIdForUpdate(REPORT_ID);
        verify(userValidationService).getUserOrThrow(ADMIN_ID);
    }

    @Test
    void shouldRejectAdminResolvingReportUsingAnotherAdminId() {
        authenticate(createUser(ADMIN_ID), "ROLE_ADMIN");

        assertThrows(
                AccessDeniedException.class,
                () -> reportService.resolveReport(
                        REPORT_ID,
                        OTHER_ADMIN_ID,
                        createRejectedResolution()
                )
        );

        verifyNoInteractions(reportRepository, userValidationService);
    }

    @Test
    void shouldRejectNonAdminResolvingReport() {
        authenticate(createUser(ADMIN_ID), "ROLE_USER");

        assertThrows(
                AccessDeniedException.class,
                () -> reportService.resolveReport(
                        REPORT_ID,
                        ADMIN_ID,
                        createRejectedResolution()
                )
        );

        verifyNoInteractions(reportRepository, userValidationService);
    }

    private void authenticate(User user, String authority) {
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                user,
                null,
                List.of(new SimpleGrantedAuthority(authority))
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private OwnerNoShowResolutionDTO createRejectedResolution() {
        OwnerNoShowResolutionDTO resolution = new OwnerNoShowResolutionDTO();
        resolution.setDecision(OwnerNoShowResolutionDecision.REJECTED);
        resolution.setResolutionDetails("Report evidence was insufficient");

        return resolution;
    }

    private OwnerNoShowReport createOpenReport() {
        return OwnerNoShowReport.builder()
                .id(REPORT_ID)
                .rental(Rental.builder().id(RENTAL_ID).build())
                .reporter(createUser(200L))
                .status(OwnerNoShowReportStatus.OPEN)
                .details("Owner was not at the pickup location")
                .reportedAt(CURRENT_TIME.minusMinutes(30))
                .build();
    }

    private User createUser(Long id) {
        return User.builder()
                .id(id)
                .build();
    }

    @Configuration
    @EnableMethodSecurity
    static class TestConfiguration {

        @Bean
        OwnerNoShowReportService reportService(
                OwnerNoShowReportRepository reportRepository,
                RentalRepository rentalRepository,
                CarValidationService carValidationService,
                UserValidationService userValidationService,
                PaymentService paymentService,
                CarAvailabilityService availabilityService,
                RentalStatusHistoryService historyService,
                Clock clock
        ) {
            return new OwnerNoShowReportServiceImpl(
                    reportRepository,
                    rentalRepository,
                    carValidationService,
                    userValidationService,
                    paymentService,
                    availabilityService,
                    historyService,
                    clock
            );
        }

        @Bean
        OwnerNoShowReportRepository reportRepository() {
            return mock(OwnerNoShowReportRepository.class);
        }

        @Bean
        RentalRepository rentalRepository() {
            return mock(RentalRepository.class);
        }

        @Bean
        CarValidationService carValidationService() {
            return mock(CarValidationService.class);
        }

        @Bean
        UserValidationService userValidationService() {
            return mock(UserValidationService.class);
        }

        @Bean
        PaymentService paymentService() {
            return mock(PaymentService.class);
        }

        @Bean
        CarAvailabilityService availabilityService() {
            return mock(CarAvailabilityService.class);
        }

        @Bean
        RentalStatusHistoryService historyService() {
            return mock(RentalStatusHistoryService.class);
        }

        @Bean
        Clock clock() {
            return Clock.fixed(
                    CURRENT_TIME.toInstant(ZoneOffset.UTC),
                    ZoneOffset.UTC
            );
        }
    }
}
