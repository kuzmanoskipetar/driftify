package com.driftify.report.service.impl;

import com.driftify.exception.InvalidOperationException;
import com.driftify.car.listing.model.Car;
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
import com.driftify.car.availability.service.CarAvailabilityService;
import com.driftify.car.listing.service.CarValidationService;
import com.driftify.payment.service.PaymentService;
import com.driftify.user.service.UserValidationService;
import com.driftify.rental.service.impl.RentalStatusHistoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OwnerNoShowReportServiceImplTest {

    private static final Long REPORT_ID = 50L;

    private static final Long RENTAL_ID = 100L;

    private static final Long CAR_ID = 150L;

    private static final Long RENTER_ID = 200L;

    private static final Long ADMIN_ID = 250L;

    private static final LocalDateTime CURRENT_TIME = LocalDateTime.of(2026, 12, 10, 15, 0);

    private static final LocalDate START_DATE = LocalDate.of(2026, 12, 10);

    private static final LocalDate END_DATE = LocalDate.of(2026, 12, 15);

    @Mock
    private OwnerNoShowReportRepository reportRepository;

    @Mock
    private RentalRepository rentalRepository;

    @Mock
    private CarValidationService carValidationService;

    @Mock
    private UserValidationService userValidationService;

    @Mock
    private PaymentService paymentService;

    @Mock
    private CarAvailabilityService availabilityService;

    @Mock
    private RentalStatusHistoryService historyService;

    private OwnerNoShowReportServiceImpl reportService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                CURRENT_TIME.toInstant(ZoneOffset.UTC),
                ZoneOffset.UTC
        );

        reportService = new OwnerNoShowReportServiceImpl(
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

    @Test
    void shouldCreateOwnerNoShowReportAfterPickupOpens() {
        User renter = createUser(RENTER_ID);
        Rental rental = createApprovedRental(renter);
        OwnerNoShowReportRequestDTO request = createReportRequest();

        when(userValidationService.getUserOrThrow(RENTER_ID))
                .thenReturn(renter);
        when(rentalRepository.findByIdForStatusUpdate(RENTAL_ID))
                .thenReturn(Optional.of(rental));
        when(reportRepository.existsByRentalId(RENTAL_ID))
                .thenReturn(false);
        when(reportRepository.save(any(OwnerNoShowReport.class)))
                .thenAnswer(invocation -> {
                    OwnerNoShowReport report = invocation.getArgument(0);
                    report.setId(REPORT_ID);

                    return report;
                });

        OwnerNoShowReportResponseDTO response = reportService.createReport(
                RENTAL_ID,
                RENTER_ID,
                request
        );

        assertAll(
                () -> assertEquals(REPORT_ID, response.getId()),
                () -> assertEquals(RENTAL_ID, response.getRentalId()),
                () -> assertEquals(RENTER_ID, response.getReporterId()),
                () -> assertEquals(OwnerNoShowReportStatus.OPEN, response.getStatus()),
                () -> assertEquals("Owner was not at the pickup location", response.getDetails()),
                () -> assertEquals(CURRENT_TIME, response.getReportedAt()),
                () -> assertNull(response.getResolvedAt())
        );

        verify(paymentService).verifyRentalIsPaid(RENTAL_ID);
    }

    @Test
    void shouldRejectReportBeforeScheduledPickupTime() {
        User renter = createUser(RENTER_ID);
        Rental rental = createApprovedRental(renter);
        rental.setScheduledPickupAt(CURRENT_TIME.plusMinutes(1));

        when(userValidationService.getUserOrThrow(RENTER_ID))
                .thenReturn(renter);
        when(rentalRepository.findByIdForStatusUpdate(RENTAL_ID))
                .thenReturn(Optional.of(rental));

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> reportService.createReport(RENTAL_ID, RENTER_ID, createReportRequest())
        );

        assertEquals(
                "The owner cannot be reported before the scheduled pickup time",
                exception.getMessage()
        );

        verifyNoInteractions(paymentService, reportRepository);
    }

    @Test
    void shouldConfirmReportRefundPaymentAndReleaseRentalDates() {
        User renter = createUser(RENTER_ID);
        User admin = createUser(ADMIN_ID);
        Rental rental = createApprovedRental(renter);
        OwnerNoShowReport report = createOpenReport(rental, renter);
        OwnerNoShowResolutionDTO resolution = createResolution(OwnerNoShowResolutionDecision.CONFIRMED);

        when(reportRepository.findRentalIdById(REPORT_ID))
                .thenReturn(Optional.of(RENTAL_ID));
        when(rentalRepository.findCarIdByRentalId(RENTAL_ID))
                .thenReturn(Optional.of(CAR_ID));
        when(rentalRepository.findByIdForStatusUpdate(RENTAL_ID))
                .thenReturn(Optional.of(rental));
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
                () -> assertEquals(RentalStatus.OWNER_NO_SHOW, rental.getStatus()),
                () -> assertEquals(CURRENT_TIME, rental.getStatusUpdatedAt()),
                () -> assertEquals(OwnerNoShowReportStatus.CONFIRMED, report.getStatus()),
                () -> assertSame(admin, report.getResolvedBy()),
                () -> assertEquals(CURRENT_TIME, report.getResolvedAt()),
                () -> assertEquals(OwnerNoShowReportStatus.CONFIRMED, response.getStatus())
        );

        InOrder lockOrder = inOrder(
                carValidationService,
                rentalRepository,
                reportRepository
        );

        lockOrder.verify(carValidationService).getCarForUpdateOrThrow(CAR_ID);
        lockOrder.verify(rentalRepository).findByIdForStatusUpdate(RENTAL_ID);
        lockOrder.verify(reportRepository).findByIdForUpdate(REPORT_ID);

        verify(paymentService).verifyRentalIsPaid(RENTAL_ID);
        verify(paymentService).handlePaymentForRentalCancellation(RENTAL_ID, CURRENT_TIME);
        verify(availabilityService).unblockCarDatesInternal(CAR_ID, START_DATE, END_DATE);
        verify(historyService).recordUserTransition(
                rental,
                RentalStatus.APPROVED,
                RentalStatus.OWNER_NO_SHOW,
                admin,
                RentalCancellationReason.OWNER_NO_SHOW,
                "Owner did not provide the car",
                CURRENT_TIME
        );
    }

    @Test
    void shouldRejectReportWithoutChangingRentalOrPayment() {
        User renter = createUser(RENTER_ID);
        User admin = createUser(ADMIN_ID);
        Rental rental = createApprovedRental(renter);
        OwnerNoShowReport report = createOpenReport(rental, renter);
        OwnerNoShowResolutionDTO resolution = createResolution(OwnerNoShowResolutionDecision.REJECTED);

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
                () -> assertEquals(RentalStatus.APPROVED, rental.getStatus()),
                () -> assertEquals(OwnerNoShowReportStatus.REJECTED, report.getStatus()),
                () -> assertEquals(OwnerNoShowReportStatus.REJECTED, response.getStatus())
        );

        verifyNoInteractions(
                carValidationService,
                paymentService,
                availabilityService,
                historyService
        );
        verify(rentalRepository, never()).findByIdForStatusUpdate(anyLong());
    }

    private OwnerNoShowReportRequestDTO createReportRequest() {
        OwnerNoShowReportRequestDTO request = new OwnerNoShowReportRequestDTO();
        request.setDetails("  Owner was not at the pickup location  ");

        return request;
    }

    private OwnerNoShowResolutionDTO createResolution(OwnerNoShowResolutionDecision decision) {
        OwnerNoShowResolutionDTO resolution = new OwnerNoShowResolutionDTO();
        resolution.setDecision(decision);
        resolution.setResolutionDetails("  Owner did not provide the car  ");

        return resolution;
    }

    private OwnerNoShowReport createOpenReport(Rental rental, User renter) {
        return OwnerNoShowReport.builder()
                .id(REPORT_ID)
                .rental(rental)
                .reporter(renter)
                .status(OwnerNoShowReportStatus.OPEN)
                .details("Owner was not at the pickup location")
                .reportedAt(CURRENT_TIME.minusMinutes(30))
                .build();
    }

    private Rental createApprovedRental(User renter) {
        Car car = Car.builder()
                .id(CAR_ID)
                .build();

        return Rental.builder()
                .id(RENTAL_ID)
                .car(car)
                .renter(renter)
                .status(RentalStatus.APPROVED)
                .startDate(START_DATE)
                .endDate(END_DATE)
                .scheduledPickupAt(START_DATE.atTime(14, 0))
                .scheduledReturnAt(END_DATE.atTime(10, 0))
                .build();
    }

    private User createUser(Long id) {
        return User.builder()
                .id(id)
                .build();
    }
}
