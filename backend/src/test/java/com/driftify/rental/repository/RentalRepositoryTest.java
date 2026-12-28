package com.driftify.rental.repository;

import com.driftify.car.listing.model.Car;
import com.driftify.payment.model.Payment;
import com.driftify.rental.model.Rental;
import com.driftify.car.availability.dto.AvailabilityConflictRentalResponseDTO;
import com.driftify.rental.model.RentalStatusHistory;
import com.driftify.user.model.User;
import com.driftify.car.listing.model.embedded.Address;
import com.driftify.car.listing.model.enumeration.FuelType;
import com.driftify.payment.model.enumeration.PaymentCurrency;
import com.driftify.payment.model.enumeration.PaymentState;
import com.driftify.payment.model.enumeration.PaymentStatus;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.rental.model.enumeration.RentalTransitionActorType;
import com.driftify.car.listing.model.enumeration.Transmission;
import com.driftify.rental.repository.projection.RentalDashboardStats;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers
class RentalRepositoryTest {

    private static final LocalDate AUGUST_10 = LocalDate.of(2026, 8, 10);
    private static final LocalDate AUGUST_15 = LocalDate.of(2026, 8, 15);

    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("driftify_test")
                    .withUsername("test")
                    .withPassword("test");

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private RentalRepository rentalRepository;

    @Autowired
    private RentalStatusHistoryRepository historyRepository;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void shouldMarkOnlyOverlappingPendingRentalsAsUnavailable() {
        User owner = saveUser("overlap_owner", "overlap-owner@driftify.com", "+38970000101");
        User renter = saveUser("overlap_renter", "overlap-renter@driftify.com", "+38970000102");

        Car approvedCar = saveCar(owner, "Approved car");
        Car unrelatedCar = saveCar(owner, "Unrelated car");

        Rental approvedRental = saveRental(
                approvedCar,
                renter,
                AUGUST_10,
                AUGUST_15,
                RentalStatus.APPROVED,
                "250.00"
        );

        Rental overlappingStart = saveRental(
                approvedCar,
                renter,
                LocalDate.of(2026, 8, 8),
                LocalDate.of(2026, 8, 11),
                RentalStatus.PENDING,
                "150.00"
        );
        Rental overlappingEnd = saveRental(
                approvedCar,
                renter,
                LocalDate.of(2026, 8, 14),
                LocalDate.of(2026, 8, 17),
                RentalStatus.PENDING,
                "150.00"
        );
        Rental touchingStart = saveRental(
                approvedCar,
                renter,
                LocalDate.of(2026, 8, 5),
                AUGUST_10,
                RentalStatus.PENDING,
                "250.00"
        );
        Rental touchingEnd = saveRental(
                approvedCar,
                renter,
                AUGUST_15,
                LocalDate.of(2026, 8, 18),
                RentalStatus.PENDING,
                "150.00"
        );
        Rental alreadyRejected = saveRental(
                approvedCar,
                renter,
                LocalDate.of(2026, 8, 11),
                LocalDate.of(2026, 8, 13),
                RentalStatus.REJECTED,
                "100.00"
        );
        Rental otherCarRental = saveRental(
                unrelatedCar,
                renter,
                LocalDate.of(2026, 8, 11),
                LocalDate.of(2026, 8, 13),
                RentalStatus.PENDING,
                "100.00"
        );

        LocalDateTime updatedAt = LocalDateTime.of(2026, 8, 1, 10, 30);

        rentalRepository.markOverlappingPendingRentalsAsUnavailable(
                approvedCar.getId(),
                approvedRental.getId(),
                approvedRental.getStartDate(),
                approvedRental.getEndDate(),
                updatedAt
        );

        entityManager.clear();

        assertAll(
                () -> assertRentalState(approvedRental.getId(), RentalStatus.APPROVED, null),
                () -> assertRentalState(overlappingStart.getId(), RentalStatus.UNAVAILABLE, updatedAt),
                () -> assertRentalState(overlappingEnd.getId(), RentalStatus.UNAVAILABLE, updatedAt),
                () -> assertSystemHistory(
                        overlappingStart.getId(),
                        RentalStatus.PENDING,
                        RentalStatus.UNAVAILABLE,
                        updatedAt
                ),
                () -> assertSystemHistory(
                        overlappingEnd.getId(),
                        RentalStatus.PENDING,
                        RentalStatus.UNAVAILABLE,
                        updatedAt
                ),
                () -> assertRentalState(touchingStart.getId(), RentalStatus.PENDING, null),
                () -> assertRentalState(touchingEnd.getId(), RentalStatus.PENDING, null),
                () -> assertRentalState(alreadyRejected.getId(), RentalStatus.REJECTED, null),
                () -> assertRentalState(otherCarRental.getId(), RentalStatus.PENDING, null)
        );
    }

    @Test
    void shouldMarkOnlyPendingRentalsOverlappingBlockedPeriodAsUnavailable() {
        User owner = saveUser("blocked_owner", "blocked-owner@driftify.com", "+38970000111");
        User renter = saveUser("blocked_renter", "blocked-renter@driftify.com", "+38970000112");

        Car blockedCar = saveCar(owner, "Blocked car");
        Car unrelatedCar = saveCar(owner, "Other blocked car");

        Rental overlappingRental = saveRental(
                blockedCar,
                renter,
                LocalDate.of(2026, 8, 12),
                LocalDate.of(2026, 8, 18),
                RentalStatus.PENDING,
                "300.00"
        );
        Rental endingAtBlockedStart = saveRental(
                blockedCar,
                renter,
                LocalDate.of(2026, 8, 5),
                AUGUST_10,
                RentalStatus.PENDING,
                "250.00"
        );
        Rental startingAtBlockedEnd = saveRental(
                blockedCar,
                renter,
                AUGUST_15,
                LocalDate.of(2026, 8, 20),
                RentalStatus.PENDING,
                "250.00"
        );
        Rental approvedRental = saveRental(
                blockedCar,
                renter,
                LocalDate.of(2026, 8, 11),
                LocalDate.of(2026, 8, 13),
                RentalStatus.APPROVED,
                "100.00"
        );
        Rental unrelatedRental = saveRental(
                unrelatedCar,
                renter,
                LocalDate.of(2026, 8, 11),
                LocalDate.of(2026, 8, 13),
                RentalStatus.PENDING,
                "100.00"
        );

        LocalDateTime updatedAt = LocalDateTime.of(2026, 8, 2, 12, 0);

        int affectedPendingRequestCount = rentalRepository.markPendingRentalsAsUnavailableForBlockedPeriod(
                blockedCar.getId(),
                AUGUST_10,
                AUGUST_15,
                updatedAt
        );

        entityManager.clear();

        assertAll(
                () -> assertEquals(1, affectedPendingRequestCount),
                () -> assertRentalState(overlappingRental.getId(), RentalStatus.UNAVAILABLE, updatedAt),
                () -> assertSystemHistory(
                        overlappingRental.getId(),
                        RentalStatus.PENDING,
                        RentalStatus.UNAVAILABLE,
                        updatedAt
                ),
                () -> assertRentalState(endingAtBlockedStart.getId(), RentalStatus.PENDING, null),
                () -> assertRentalState(startingAtBlockedEnd.getId(), RentalStatus.PENDING, null),
                () -> assertRentalState(approvedRental.getId(), RentalStatus.APPROVED, null),
                () -> assertRentalState(unrelatedRental.getId(), RentalStatus.PENDING, null)
        );
    }

    @Test
    void shouldCountOnlyPendingRentalsOverlappingBlockedPeriod() {
        User owner = saveUser("preview_owner", "preview-owner@driftify.com", "+38970000131");
        User renter = saveUser("preview_renter", "preview-renter@driftify.com", "+38970000132");

        Car previewedCar = saveCar(owner, "Previewed car");
        Car unrelatedCar = saveCar(owner, "Unrelated preview car");

        saveRental(
                previewedCar,
                renter,
                LocalDate.of(2026, 8, 8),
                LocalDate.of(2026, 8, 11),
                RentalStatus.PENDING,
                "150.00"
        );
        saveRental(
                previewedCar,
                renter,
                LocalDate.of(2026, 8, 14),
                LocalDate.of(2026, 8, 17),
                RentalStatus.PENDING,
                "150.00"
        );
        saveRental(
                previewedCar,
                renter,
                LocalDate.of(2026, 8, 5),
                AUGUST_10,
                RentalStatus.PENDING,
                "250.00"
        );
        saveRental(
                previewedCar,
                renter,
                AUGUST_15,
                LocalDate.of(2026, 8, 18),
                RentalStatus.PENDING,
                "150.00"
        );
        saveRental(
                previewedCar,
                renter,
                LocalDate.of(2026, 8, 11),
                LocalDate.of(2026, 8, 13),
                RentalStatus.APPROVED,
                "100.00"
        );
        saveRental(
                unrelatedCar,
                renter,
                LocalDate.of(2026, 8, 11),
                LocalDate.of(2026, 8, 13),
                RentalStatus.PENDING,
                "100.00"
        );

        long affectedPendingRequests = rentalRepository.countPendingRentalsOverlappingPeriod(
                previewedCar.getId(),
                AUGUST_10,
                AUGUST_15
        );

        assertEquals(2L, affectedPendingRequests);
    }

    @Test
    void shouldReturnPaginatedPendingRentalsOverlappingBlockedPeriod() {
        User owner = saveUser("details_owner", "details-owner@driftify.com", "+38970000133");
        User renter = saveUser("details_renter", "details-renter@driftify.com", "+38970000134");

        Car previewedCar = saveCar(owner, "Detailed preview car");

        Rental firstOverlappingRental = saveRental(
                previewedCar,
                renter,
                LocalDate.of(2026, 8, 8),
                LocalDate.of(2026, 8, 11),
                RentalStatus.PENDING,
                "150.00"
        );
        Rental secondOverlappingRental = saveRental(
                previewedCar,
                renter,
                LocalDate.of(2026, 8, 14),
                LocalDate.of(2026, 8, 17),
                RentalStatus.PENDING,
                "150.00"
        );
        saveRental(
                previewedCar,
                renter,
                LocalDate.of(2026, 8, 5),
                AUGUST_10,
                RentalStatus.PENDING,
                "250.00"
        );

        Page<AvailabilityConflictRentalResponseDTO> firstPage = rentalRepository.findPendingRentalsOverlappingPeriod(
                previewedCar.getId(),
                AUGUST_10,
                AUGUST_15,
                PageRequest.of(0, 1, Sort.by(Sort.Direction.ASC, "id"))
        );

        Page<AvailabilityConflictRentalResponseDTO> secondPage = rentalRepository.findPendingRentalsOverlappingPeriod(
                previewedCar.getId(),
                AUGUST_10,
                AUGUST_15,
                PageRequest.of(1, 1, Sort.by(Sort.Direction.ASC, "id"))
        );

        assertAll(
                () -> assertEquals(2, firstPage.getTotalElements()),
                () -> assertEquals(2, firstPage.getTotalPages()),
                () -> assertEquals(firstOverlappingRental.getId(), firstPage.getContent().get(0).getRentalId()),
                () -> assertEquals(secondOverlappingRental.getId(), secondPage.getContent().get(0).getRentalId()),
                () -> assertEquals(renter.getId(), firstPage.getContent().get(0).getRenterId()),
                () -> assertEquals("Test User", firstPage.getContent().get(0).getRenterName())
        );
    }

    @Test
    void shouldExpireOnlyPendingRentalsStartingBeforeToday() {
        User owner = saveUser("expiration_owner", "expiration-owner@driftify.com", "+38970000121");
        User renter = saveUser("expiration_renter", "expiration-renter@driftify.com", "+38970000122");

        Car car = saveCar(owner, "Expiration car");

        LocalDate today = LocalDate.of(2026, 9, 10);

        Rental stalePendingRental = saveRental(
                car,
                renter,
                LocalDate.of(2026, 9, 8),
                LocalDate.of(2026, 9, 9),
                RentalStatus.PENDING,
                "50.00"
        );
        Rental startingToday = saveRental(
                car,
                renter,
                today,
                LocalDate.of(2026, 9, 12),
                RentalStatus.PENDING,
                "100.00"
        );
        Rental futurePendingRental = saveRental(
                car,
                renter,
                LocalDate.of(2026, 9, 12),
                LocalDate.of(2026, 9, 14),
                RentalStatus.PENDING,
                "100.00"
        );
        Rental staleApprovedRental = saveRental(
                car,
                renter,
                LocalDate.of(2026, 9, 8),
                LocalDate.of(2026, 9, 9),
                RentalStatus.APPROVED,
                "50.00"
        );

        LocalDateTime expiredAt = LocalDateTime.of(2026, 9, 10, 0, 5);

        rentalRepository.expirePendingRentalsStartingBefore(
                today,
                expiredAt
        );
        rentalRepository.expirePendingRentalsStartingBefore(
                today,
                expiredAt.plusMinutes(5)
        );

        entityManager.clear();

        assertAll(
                () -> assertRentalState(stalePendingRental.getId(), RentalStatus.EXPIRED, expiredAt),
                () -> assertSystemHistory(
                        stalePendingRental.getId(),
                        RentalStatus.PENDING,
                        RentalStatus.EXPIRED,
                        expiredAt
                ),
                () -> assertRentalState(startingToday.getId(), RentalStatus.PENDING, null),
                () -> assertRentalState(futurePendingRental.getId(), RentalStatus.PENDING, null),
                () -> assertRentalState(staleApprovedRental.getId(), RentalStatus.APPROVED, null)
        );
    }

    @Test
    void shouldMarkOnlyPaidOverdueApprovedRentalsAsNoShow() {
        User owner = saveUser("no_show_owner", "no-show-owner@driftify.com", "+38970000141");
        User renter = saveUser("no_show_renter", "no-show-renter@driftify.com", "+38970000142");

        Car car = saveCar(owner, "No-show car");

        Rental paidOverdueRental = saveRental(
                car,
                renter,
                LocalDate.of(2026, 11, 10),
                LocalDate.of(2026, 11, 15),
                RentalStatus.APPROVED,
                "250.00"
        );
        Rental unpaidOverdueRental = saveRental(
                car,
                renter,
                LocalDate.of(2026, 11, 16),
                LocalDate.of(2026, 11, 20),
                RentalStatus.APPROVED,
                "200.00"
        );
        Rental paidFutureRental = saveRental(
                car,
                renter,
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 5),
                RentalStatus.APPROVED,
                "200.00"
        );

        saveSucceededPayment(paidOverdueRental);
        saveSucceededPayment(paidFutureRental);

        LocalDateTime noShowAt = LocalDateTime.of(2026, 11, 30, 10, 5);

        rentalRepository.markPaidApprovedRentalsAsNoShow(noShowAt, 100);
        rentalRepository.markPaidApprovedRentalsAsNoShow(noShowAt.plusMinutes(5), 100);

        entityManager.clear();

        assertAll(
                () -> assertRentalState(paidOverdueRental.getId(), RentalStatus.NO_SHOW, noShowAt),
                () -> assertSystemHistory(
                        paidOverdueRental.getId(),
                        RentalStatus.APPROVED,
                        RentalStatus.NO_SHOW,
                        noShowAt
                ),
                () -> assertRentalState(unpaidOverdueRental.getId(), RentalStatus.APPROVED, null),
                () -> assertRentalState(paidFutureRental.getId(), RentalStatus.APPROVED, null)
        );
    }

    @Test
    void shouldMarkOnlyPendingRentalsOfDeactivatedCarAsUnavailable() {
        User owner = saveUser("deactivation_owner", "deactivation-owner@driftify.com", "+38970000131");
        User renter = saveUser("deactivation_renter", "deactivation-renter@driftify.com", "+38970000132");

        Car deactivatedCar = saveCar(owner, "Deactivated car");
        Car activeCar = saveCar(owner, "Active car");

        Rental pendingRental = saveRental(
                deactivatedCar,
                renter,
                LocalDate.of(2026, 10, 1),
                LocalDate.of(2026, 10, 3),
                RentalStatus.PENDING,
                "100.00"
        );
        Rental approvedRental = saveRental(
                deactivatedCar,
                renter,
                LocalDate.of(2026, 10, 5),
                LocalDate.of(2026, 10, 7),
                RentalStatus.APPROVED,
                "100.00"
        );
        Rental otherCarRental = saveRental(
                activeCar,
                renter,
                LocalDate.of(2026, 10, 1),
                LocalDate.of(2026, 10, 3),
                RentalStatus.PENDING,
                "100.00"
        );

        LocalDateTime updatedAt = LocalDateTime.of(2026, 9, 20, 14, 0);

        rentalRepository.markPendingRentalsAsUnavailableForDeactivatedCar(
                deactivatedCar.getId(),
                updatedAt
        );

        entityManager.clear();

        assertAll(
                () -> assertRentalState(pendingRental.getId(), RentalStatus.UNAVAILABLE, updatedAt),
                () -> assertSystemHistory(
                        pendingRental.getId(),
                        RentalStatus.PENDING,
                        RentalStatus.UNAVAILABLE,
                        updatedAt
                ),
                () -> assertRentalState(approvedRental.getId(), RentalStatus.APPROVED, null),
                () -> assertRentalState(otherCarRental.getId(), RentalStatus.PENDING, null)
        );
    }

    @Test
    void shouldCalculateRentalCounts() {
        User owner = saveUser("dashboard_owner", "dashboard-owner@driftify.com", "+38970000141");
        User renter = saveUser("dashboard_renter", "dashboard-renter@driftify.com", "+38970000142");
        User unrelatedOwner = saveUser("unrelated_dashboard_owner", "unrelated-dashboard-owner@driftify.com", "+38970000143");

        Car firstCar = saveCar(owner, "First dashboard car");
        Car secondCar = saveCar(owner, "Second dashboard car");
        Car unrelatedCar = saveCar(unrelatedOwner, "Unrelated dashboard car");

        saveRental(
                firstCar,
                renter,
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 3),
                RentalStatus.COMPLETED,
                "100.00"
        );
        saveRental(
                secondCar,
                renter,
                LocalDate.of(2026, 11, 5),
                LocalDate.of(2026, 11, 8),
                RentalStatus.COMPLETED,
                "150.00"
        );
        saveRental(
                firstCar,
                renter,
                LocalDate.of(2026, 11, 10),
                LocalDate.of(2026, 11, 12),
                RentalStatus.CANCELLED,
                "100.00"
        );
        saveRental(
                unrelatedCar,
                renter,
                LocalDate.of(2026, 11, 15),
                LocalDate.of(2026, 11, 17),
                RentalStatus.COMPLETED,
                "500.00"
        );

        RentalDashboardStats ownerStats = rentalRepository
                .findDashboardStatsByCarOwnerId(owner.getId());

        RentalDashboardStats renterStats = rentalRepository
                .findDashboardStatsByRenterId(renter.getId());

        assertAll(
                () -> assertEquals(2L, rentalRepository.countByCarOwnerIdAndStatus(owner.getId(), RentalStatus.COMPLETED)),
                () -> assertEquals(3L, rentalRepository.countByRenterIdAndStatus(renter.getId(), RentalStatus.COMPLETED)),
                () -> assertEquals(4L, rentalRepository.countByRenterId(renter.getId())),
                () -> assertEquals(3L, ownerStats.getTotalRentals()),
                () -> assertEquals(2L, ownerStats.getCompletedRentals()),
                () -> assertEquals(4L, renterStats.getTotalRentals()),
                () -> assertEquals(3L, renterStats.getCompletedRentals())
        );
    }

    private void assertRentalState(Long rentalId, RentalStatus expectedStatus, LocalDateTime expectedStatusUpdatedAt) {
        Rental rental = rentalRepository.findById(rentalId).orElseThrow();

        assertAll(
                () -> assertEquals(expectedStatus, rental.getStatus()),
                () -> assertEquals(expectedStatusUpdatedAt, rental.getStatusUpdatedAt())
        );
    }

    private void assertSystemHistory(
            Long rentalId,
            RentalStatus oldStatus,
            RentalStatus newStatus,
            LocalDateTime transitionedAt
    ) {
        List<RentalStatusHistory> historyEntries = historyRepository
                .findByRentalIdOrderByTransitionedAtAscIdAsc(rentalId);

        assertEquals(1, historyEntries.size());

        RentalStatusHistory history = historyEntries.get(0);

        assertAll(
                () -> assertEquals(oldStatus, history.getOldStatus()),
                () -> assertEquals(newStatus, history.getNewStatus()),
                () -> assertEquals(RentalTransitionActorType.SYSTEM, history.getActorType()),
                () -> assertNull(history.getActorUser()),
                () -> assertNull(history.getCancellationReason()),
                () -> assertNull(history.getCancellationDetails()),
                () -> assertEquals(transitionedAt, history.getTransitionedAt())
        );
    }

    private User saveUser(String username, String email, String phoneNumber) {
        User user = User.builder()
                .username(username)
                .firstName("Test")
                .lastName("User")
                .password("password")
                .email(email)
                .phoneNumber(phoneNumber)
                .build();

        return entityManager.persistAndFlush(user);
    }

    private void saveSucceededPayment(Rental rental) {
        LocalDateTime paymentTime = LocalDateTime.now();

        Payment payment = Payment.builder()
                .rental(rental)
                .status(PaymentState.SUCCEEDED)
                .currency(PaymentCurrency.EUR)
                .grossAmount(rental.getTotalPrice())
                .platformFeeAmount(rental.getTotalPrice()
                        .multiply(new BigDecimal("0.10"))
                        .setScale(2, RoundingMode.HALF_UP))
                .ownerAmount(rental.getTotalPrice()
                        .multiply(new BigDecimal("0.90"))
                        .setScale(2, RoundingMode.HALF_UP))
                .paymentDueAt(paymentTime.plusDays(1))
                .statusUpdatedAt(paymentTime)
                .paidAt(paymentTime)
                .build();

        entityManager.persistAndFlush(payment);
    }

    private Car saveCar(User owner, String model) {
        Car car = Car.builder()
                .owner(owner)
                .brand("Test brand")
                .model(model)
                .category("Sedan")
                .mileage(10_000)
                .seatingCapacity(5)
                .firstRegistration(LocalDate.of(2020, 1, 1))
                .numberOfDoors(4)
                .fuelType(FuelType.PETROL)
                .transmission(Transmission.MANUAL)
                .fuelConsumption(6.0)
                .dailyRate(new BigDecimal("50.00"))
                .additionalFeatures(Map.of())
                .location(Address.builder()
                        .country("Macedonia")
                        .city("Skopje")
                        .build())
                .build();

        return entityManager.persistAndFlush(car);
    }

    private Rental saveRental(
            Car car,
            User renter,
            LocalDate startDate,
            LocalDate endDate,
            RentalStatus status,
            String totalPrice
    ) {
        long totalDays = ChronoUnit.DAYS.between(startDate, endDate);

        Rental rental = Rental.builder()
                .car(car)
                .renter(renter)
                .startDate(startDate)
                .endDate(endDate)
                .scheduledPickupAt(startDate.atTime(14, 0))
                .scheduledReturnAt(endDate.atTime(10, 0))
                .status(status)
                .dailyRate(new BigDecimal("50.00"))
                .totalDays(totalDays)
                .totalPrice(new BigDecimal(totalPrice))
                .paymentStatus(PaymentStatus.COMPLETED)
                .build();

        return entityManager.persistAndFlush(rental);
    }
}
