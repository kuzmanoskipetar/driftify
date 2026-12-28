package com.driftify.payment.repository;

import com.driftify.car.listing.model.Car;
import com.driftify.payment.model.Payment;
import com.driftify.rental.model.Rental;
import com.driftify.user.model.User;
import com.driftify.car.listing.model.embedded.Address;
import com.driftify.car.listing.model.enumeration.FuelType;
import com.driftify.payment.model.enumeration.PaymentCurrency;
import com.driftify.payment.model.enumeration.PaymentProvider;
import com.driftify.payment.model.enumeration.PaymentState;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.car.listing.model.enumeration.Transmission;
import com.driftify.payment.service.PaymentExpirationCandidate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers
class PaymentRepositoryTest {

    private static final BigDecimal GROSS_AMOUNT = new BigDecimal("500.00");
    private static final BigDecimal PLATFORM_FEE_AMOUNT = new BigDecimal("50.00");
    private static final BigDecimal OWNER_AMOUNT = new BigDecimal("450.00");

    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("driftify_test")
                    .withUsername("test")
                    .withPassword("test");

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private PaymentRepository paymentRepository;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void shouldPersistAndFindPaymentByRentalId() {
        Rental rental = saveRental();
        LocalDateTime statusUpdatedAt = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
        LocalDateTime paymentDueAt = statusUpdatedAt.plusHours(24);

        Payment savedPayment = paymentRepository.saveAndFlush(
                buildPayment(
                        rental,
                        GROSS_AMOUNT,
                        PLATFORM_FEE_AMOUNT,
                        OWNER_AMOUNT,
                        BigDecimal.ZERO,
                        paymentDueAt,
                        statusUpdatedAt
                )
        );

        entityManager.clear();

        Payment foundPayment = paymentRepository
                .findByRentalId(rental.getId())
                .orElseThrow();

        assertAll(
                () -> assertEquals(savedPayment.getId(), foundPayment.getId()),
                () -> assertEquals(rental.getId(), foundPayment.getRental().getId()),
                () -> assertEquals(PaymentState.REQUIRES_PAYMENT, foundPayment.getStatus()),
                () -> assertEquals(PaymentCurrency.EUR, foundPayment.getCurrency()),
                () -> assertEquals(0, GROSS_AMOUNT.compareTo(foundPayment.getGrossAmount())),
                () -> assertEquals(0, PLATFORM_FEE_AMOUNT.compareTo(foundPayment.getPlatformFeeAmount())),
                () -> assertEquals(0, OWNER_AMOUNT.compareTo(foundPayment.getOwnerAmount())),
                () -> assertEquals(0, BigDecimal.ZERO.compareTo(foundPayment.getRefundedAmount())),
                () -> assertEquals(paymentDueAt, foundPayment.getPaymentDueAt()),
                () -> assertEquals(statusUpdatedAt, foundPayment.getStatusUpdatedAt()),
                () -> assertNotNull(foundPayment.getCreatedAt()),
                () -> assertEquals(0L, foundPayment.getVersion()),
                () -> assertTrue(paymentRepository.existsByRentalId(rental.getId()))
        );
    }

    @Test
    void shouldPersistCompleteProviderReference() {
        Rental rental = saveRental();
        LocalDateTime initiatedAt = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);

        Payment payment = buildPayment(
                rental,
                GROSS_AMOUNT,
                PLATFORM_FEE_AMOUNT,
                OWNER_AMOUNT,
                BigDecimal.ZERO,
                initiatedAt.plusHours(24),
                initiatedAt
        );

        payment.setProvider(PaymentProvider.STRIPE);
        payment.setProviderPaymentId("pi_driftify_test");
        payment.setPaymentInitiatedAt(initiatedAt);

        Payment savedPayment = paymentRepository.saveAndFlush(payment);

        entityManager.clear();

        Payment foundPayment = paymentRepository
                .findById(savedPayment.getId())
                .orElseThrow();

        assertAll(
                () -> assertEquals(PaymentProvider.STRIPE, foundPayment.getProvider()),
                () -> assertEquals("pi_driftify_test", foundPayment.getProviderPaymentId()),
                () -> assertEquals(initiatedAt, foundPayment.getPaymentInitiatedAt())
        );
    }

    @Test
    void shouldFindPaymentByProviderReferenceForWebhookUpdate() {
        Rental rental = saveRental();
        LocalDateTime initiatedAt = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);

        Payment savedPayment = paymentRepository.saveAndFlush(
                buildPaymentWithProviderReference(rental, "pi_webhook_lookup", initiatedAt)
        );

        entityManager.clear();

        Payment foundPayment = paymentRepository
                .findByProviderReferenceForWebhookUpdate(PaymentProvider.STRIPE, "pi_webhook_lookup")
                .orElseThrow();

        assertAll(
                () -> assertEquals(savedPayment.getId(), foundPayment.getId()),
                () -> assertEquals(PaymentProvider.STRIPE, foundPayment.getProvider()),
                () -> assertEquals("pi_webhook_lookup", foundPayment.getProviderPaymentId())
        );
    }

    @Test
    void shouldNotFindPaymentForDifferentProviderReference() {
        Rental rental = saveRental();
        LocalDateTime initiatedAt = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);

        paymentRepository.saveAndFlush(
                buildPaymentWithProviderReference(rental, "pi_existing_payment", initiatedAt)
        );

        entityManager.clear();

        Optional<Payment> foundPayment = paymentRepository
                .findByProviderReferenceForWebhookUpdate(PaymentProvider.STRIPE, "pi_different_payment");

        assertTrue(foundPayment.isEmpty());
    }

    @Test
    void shouldRejectPartialProviderReference() {
        Rental rental = saveRental();
        LocalDateTime statusUpdatedAt = LocalDateTime.now();

        Payment payment = buildPayment(
                rental,
                GROSS_AMOUNT,
                PLATFORM_FEE_AMOUNT,
                OWNER_AMOUNT,
                BigDecimal.ZERO,
                statusUpdatedAt.plusHours(24),
                statusUpdatedAt
        );

        payment.setProvider(PaymentProvider.STRIPE);

        assertThrows(
                DataIntegrityViolationException.class,
                () -> paymentRepository.saveAndFlush(payment)
        );
    }

    @Test
    void shouldRejectDuplicateProviderPaymentReference() {
        Rental firstRental = saveRental();
        Rental secondRental = saveAdditionalRental(firstRental);
        LocalDateTime initiatedAt = LocalDateTime.now();

        Payment firstPayment = buildPaymentWithProviderReference(
                firstRental,
                "pi_duplicate_test",
                initiatedAt
        );

        paymentRepository.saveAndFlush(firstPayment);
        entityManager.clear();

        Payment secondPayment = buildPaymentWithProviderReference(
                secondRental,
                "pi_duplicate_test",
                initiatedAt
        );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> paymentRepository.saveAndFlush(secondPayment)
        );
    }

    @Test
    void shouldRejectSecondPaymentForSameRental() {
        Rental rental = saveRental();
        LocalDateTime statusUpdatedAt = LocalDateTime.now();

        paymentRepository.saveAndFlush(
                buildPayment(
                        rental,
                        GROSS_AMOUNT,
                        PLATFORM_FEE_AMOUNT,
                        OWNER_AMOUNT,
                        BigDecimal.ZERO,
                        statusUpdatedAt.plusHours(24),
                        statusUpdatedAt
                )
        );

        entityManager.clear();

        Payment duplicatePayment = buildPayment(
                rental,
                GROSS_AMOUNT,
                PLATFORM_FEE_AMOUNT,
                OWNER_AMOUNT,
                BigDecimal.ZERO,
                statusUpdatedAt.plusHours(24),
                statusUpdatedAt
        );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> paymentRepository.saveAndFlush(duplicatePayment)
        );
    }

    @Test
    void shouldRejectPaymentWhenAmountBreakdownDoesNotEqualGrossAmount() {
        Rental rental = saveRental();
        LocalDateTime statusUpdatedAt = LocalDateTime.now();

        Payment invalidPayment = buildPayment(
                rental,
                GROSS_AMOUNT,
                new BigDecimal("25.00"),
                OWNER_AMOUNT,
                BigDecimal.ZERO,
                statusUpdatedAt.plusHours(24),
                statusUpdatedAt
        );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> paymentRepository.saveAndFlush(invalidPayment)
        );
    }

    @Test
    void shouldRejectPaymentWhenRefundedAmountExceedsGrossAmount() {
        Rental rental = saveRental();
        LocalDateTime statusUpdatedAt = LocalDateTime.now();

        Payment invalidPayment = buildPayment(
                rental,
                GROSS_AMOUNT,
                PLATFORM_FEE_AMOUNT,
                OWNER_AMOUNT,
                new BigDecimal("500.01"),
                statusUpdatedAt.plusHours(24),
                statusUpdatedAt
        );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> paymentRepository.saveAndFlush(invalidPayment)
        );
    }

    @Test
    void shouldRejectPaymentWhenDeadlineIsNotAfterCreationTime() {
        Rental rental = saveRental();
        LocalDateTime statusUpdatedAt = LocalDateTime.now();

        Payment invalidPayment = buildPayment(
                rental,
                GROSS_AMOUNT,
                PLATFORM_FEE_AMOUNT,
                OWNER_AMOUNT,
                BigDecimal.ZERO,
                statusUpdatedAt.minusHours(1),
                statusUpdatedAt
        );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> paymentRepository.saveAndFlush(invalidPayment)
        );
    }

    @Test
    void shouldCalculateFinancialDashboardTotalsFromCollectedPaymentsAndSuccessfulRefunds() {
        Rental completedRental = saveRental();
        Rental noShowRental = saveAdditionalRental(completedRental);
        Rental partiallyRefundedRental = saveAdditionalRental(completedRental);
        Rental refundPendingRental = saveAdditionalRental(completedRental);
        Rental fullyRefundedRental = saveAdditionalRental(completedRental);
        Rental unpaidRental = saveAdditionalRental(completedRental);
        Rental processingRental = saveAdditionalRental(completedRental);
        Rental cancelledRental = saveAdditionalRental(completedRental);
        LocalDateTime statusUpdatedAt = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);

        completedRental.setStatus(RentalStatus.COMPLETED);
        noShowRental.setStatus(RentalStatus.NO_SHOW);

        Payment completedPayment = buildPayment(
                completedRental,
                GROSS_AMOUNT,
                PLATFORM_FEE_AMOUNT,
                OWNER_AMOUNT,
                BigDecimal.ZERO,
                statusUpdatedAt.plusHours(24),
                statusUpdatedAt
        );
        completedPayment.setStatus(PaymentState.SUCCEEDED);

        Payment noShowPayment = buildPayment(
                noShowRental,
                GROSS_AMOUNT,
                PLATFORM_FEE_AMOUNT,
                OWNER_AMOUNT,
                BigDecimal.ZERO,
                statusUpdatedAt.plusHours(24),
                statusUpdatedAt
        );
        noShowPayment.setStatus(PaymentState.SUCCEEDED);

        Payment partiallyRefundedPayment = buildPayment(
                partiallyRefundedRental,
                GROSS_AMOUNT,
                PLATFORM_FEE_AMOUNT,
                OWNER_AMOUNT,
                new BigDecimal("200.00"),
                statusUpdatedAt.plusHours(24),
                statusUpdatedAt
        );
        partiallyRefundedPayment.setStatus(PaymentState.PARTIALLY_REFUNDED);

        Payment refundPendingPayment = buildPayment(
                refundPendingRental,
                GROSS_AMOUNT,
                PLATFORM_FEE_AMOUNT,
                OWNER_AMOUNT,
                new BigDecimal("100.00"),
                statusUpdatedAt.plusHours(24),
                statusUpdatedAt
        );
        refundPendingPayment.setStatus(PaymentState.REFUND_PENDING);

        Payment fullyRefundedPayment = buildPayment(
                fullyRefundedRental,
                GROSS_AMOUNT,
                PLATFORM_FEE_AMOUNT,
                OWNER_AMOUNT,
                GROSS_AMOUNT,
                statusUpdatedAt.plusHours(24),
                statusUpdatedAt
        );
        fullyRefundedPayment.setStatus(PaymentState.REFUNDED);

        Payment unpaidPayment = buildPayment(
                unpaidRental,
                GROSS_AMOUNT,
                PLATFORM_FEE_AMOUNT,
                OWNER_AMOUNT,
                BigDecimal.ZERO,
                statusUpdatedAt.plusHours(24),
                statusUpdatedAt
        );

        Payment processingPayment = buildPayment(
                processingRental,
                GROSS_AMOUNT,
                PLATFORM_FEE_AMOUNT,
                OWNER_AMOUNT,
                BigDecimal.ZERO,
                statusUpdatedAt.plusHours(24),
                statusUpdatedAt
        );
        processingPayment.setStatus(PaymentState.PROCESSING);

        Payment cancelledPayment = buildPayment(
                cancelledRental,
                GROSS_AMOUNT,
                PLATFORM_FEE_AMOUNT,
                OWNER_AMOUNT,
                BigDecimal.ZERO,
                statusUpdatedAt.plusHours(24),
                statusUpdatedAt
        );
        cancelledPayment.setStatus(PaymentState.CANCELLED);

        paymentRepository.saveAllAndFlush(List.of(
                completedPayment,
                noShowPayment,
                partiallyRefundedPayment,
                refundPendingPayment,
                fullyRefundedPayment,
                unpaidPayment,
                processingPayment,
                cancelledPayment
        ));

        Long ownerId = completedRental.getCar().getOwner().getId();
        Long renterId = completedRental.getRenter().getId();

        entityManager.clear();

        BigDecimal ownerRevenue = paymentRepository.calculateNetRevenueForOwner(ownerId);
        BigDecimal renterSpending = paymentRepository.calculateNetSpentByRenter(renterId);

        assertAll(
                () -> assertEquals(0, new BigDecimal("1700.00").compareTo(ownerRevenue)),
                () -> assertEquals(0, new BigDecimal("1700.00").compareTo(renterSpending))
        );
    }

    @Test
    void shouldReturnZeroFinancialDashboardTotalsWhenUserHasNoCollectedPayments() {
        BigDecimal ownerRevenue = paymentRepository.calculateNetRevenueForOwner(Long.MAX_VALUE);
        BigDecimal renterSpending = paymentRepository.calculateNetSpentByRenter(Long.MAX_VALUE);

        assertAll(
                () -> assertEquals(0, BigDecimal.ZERO.compareTo(ownerRevenue)),
                () -> assertEquals(0, BigDecimal.ZERO.compareTo(renterSpending))
        );
    }

    @Test
    void shouldFindExpirationCandidatesInDeadlineAndIdOrder() {
        Rental firstRental = saveRental();
        Rental secondRental = saveAdditionalRental(firstRental);
        Rental thirdRental = saveAdditionalRental(firstRental);
        Rental futureRental = saveAdditionalRental(firstRental);
        Rental succeededRental = saveAdditionalRental(firstRental);
        LocalDateTime statusUpdatedAt = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
        LocalDateTime expirationTime = statusUpdatedAt.plusHours(4);

        Payment firstPayment = buildPaymentWithProviderReference(
                firstRental,
                "pi_expiration_first",
                statusUpdatedAt
        );
        firstPayment.setPaymentDueAt(statusUpdatedAt.plusHours(1));

        Payment secondPayment = buildPayment(
                secondRental,
                GROSS_AMOUNT,
                PLATFORM_FEE_AMOUNT,
                OWNER_AMOUNT,
                BigDecimal.ZERO,
                statusUpdatedAt.plusHours(2),
                statusUpdatedAt
        );

        Payment thirdPayment = buildPayment(
                thirdRental,
                GROSS_AMOUNT,
                PLATFORM_FEE_AMOUNT,
                OWNER_AMOUNT,
                BigDecimal.ZERO,
                expirationTime,
                statusUpdatedAt
        );

        Payment futurePayment = buildPayment(
                futureRental,
                GROSS_AMOUNT,
                PLATFORM_FEE_AMOUNT,
                OWNER_AMOUNT,
                BigDecimal.ZERO,
                expirationTime.plusMinutes(1),
                statusUpdatedAt
        );

        Payment succeededPayment = buildPayment(
                succeededRental,
                GROSS_AMOUNT,
                PLATFORM_FEE_AMOUNT,
                OWNER_AMOUNT,
                BigDecimal.ZERO,
                statusUpdatedAt.plusHours(3),
                statusUpdatedAt
        );
        succeededPayment.setStatus(PaymentState.SUCCEEDED);

        paymentRepository.saveAllAndFlush(List.of(
                thirdPayment,
                futurePayment,
                succeededPayment,
                secondPayment,
                firstPayment
        ));

        entityManager.clear();

        List<PaymentExpirationCandidate> candidates = paymentRepository.findExpirationCandidates(
                expirationTime,
                PageRequest.of(0, 10)
        );

        assertAll(
                () -> assertEquals(3, candidates.size()),
                () -> assertEquals(firstPayment.getId(), candidates.get(0).paymentId()),
                () -> assertEquals(firstRental.getId(), candidates.get(0).rentalId()),
                () -> assertEquals(firstRental.getCar().getId(), candidates.get(0).carId()),
                () -> assertEquals(PaymentProvider.STRIPE, candidates.get(0).provider()),
                () -> assertEquals("pi_expiration_first", candidates.get(0).providerPaymentId()),
                () -> assertEquals(secondPayment.getId(), candidates.get(1).paymentId()),
                () -> assertNull(candidates.get(1).provider()),
                () -> assertNull(candidates.get(1).providerPaymentId()),
                () -> assertEquals(thirdPayment.getId(), candidates.get(2).paymentId())
        );
    }

    @Test
    void shouldLimitExpirationCandidatesToRequestedPageSize() {
        Rental firstRental = saveRental();
        Rental secondRental = saveAdditionalRental(firstRental);
        Rental thirdRental = saveAdditionalRental(firstRental);
        LocalDateTime statusUpdatedAt = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
        LocalDateTime expirationTime = statusUpdatedAt.plusHours(4);

        Payment firstPayment = buildPayment(
                firstRental,
                GROSS_AMOUNT,
                PLATFORM_FEE_AMOUNT,
                OWNER_AMOUNT,
                BigDecimal.ZERO,
                statusUpdatedAt.plusHours(1),
                statusUpdatedAt
        );

        Payment secondPayment = buildPayment(
                secondRental,
                GROSS_AMOUNT,
                PLATFORM_FEE_AMOUNT,
                OWNER_AMOUNT,
                BigDecimal.ZERO,
                statusUpdatedAt.plusHours(2),
                statusUpdatedAt
        );

        Payment thirdPayment = buildPayment(
                thirdRental,
                GROSS_AMOUNT,
                PLATFORM_FEE_AMOUNT,
                OWNER_AMOUNT,
                BigDecimal.ZERO,
                statusUpdatedAt.plusHours(3),
                statusUpdatedAt
        );

        paymentRepository.saveAllAndFlush(List.of(
                thirdPayment,
                secondPayment,
                firstPayment
        ));

        entityManager.clear();

        List<PaymentExpirationCandidate> candidates = paymentRepository.findExpirationCandidates(
                expirationTime,
                PageRequest.of(0, 2)
        );

        assertAll(
                () -> assertEquals(2, candidates.size()),
                () -> assertEquals(firstPayment.getId(), candidates.get(0).paymentId()),
                () -> assertEquals(secondPayment.getId(), candidates.get(1).paymentId())
        );
    }

    private Payment buildPayment(
            Rental rental,
            BigDecimal grossAmount,
            BigDecimal platformFeeAmount,
            BigDecimal ownerAmount,
            BigDecimal refundedAmount,
            LocalDateTime paymentDueAt,
            LocalDateTime statusUpdatedAt
    ) {
        return Payment.builder()
                .rental(rental)
                .status(PaymentState.REQUIRES_PAYMENT)
                .currency(PaymentCurrency.EUR)
                .grossAmount(grossAmount)
                .platformFeeAmount(platformFeeAmount)
                .ownerAmount(ownerAmount)
                .refundedAmount(refundedAmount)
                .paymentDueAt(paymentDueAt)
                .statusUpdatedAt(statusUpdatedAt)
                .build();
    }

    private Payment buildPaymentWithProviderReference(
            Rental rental,
            String providerPaymentId,
            LocalDateTime initiatedAt
    ) {
        Payment payment = buildPayment(
                rental,
                GROSS_AMOUNT,
                PLATFORM_FEE_AMOUNT,
                OWNER_AMOUNT,
                BigDecimal.ZERO,
                initiatedAt.plusHours(24),
                initiatedAt
        );

        payment.setProvider(PaymentProvider.STRIPE);
        payment.setProviderPaymentId(providerPaymentId);
        payment.setPaymentInitiatedAt(initiatedAt);

        return payment;
    }

    private Rental saveRental() {
        User owner = saveUser(
                "payment_owner",
                "payment-owner@driftify.com",
                "+38970000201"
        );
        User renter = saveUser(
                "payment_renter",
                "payment-renter@driftify.com",
                "+38970000202"
        );
        Car car = saveCar(owner);

        Rental rental = Rental.builder()
                .car(car)
                .renter(renter)
                .startDate(LocalDate.of(2026, 11, 10))
                .endDate(LocalDate.of(2026, 11, 15))
                .scheduledPickupAt(LocalDate.of(2026, 11, 10).atTime(14, 0))
                .scheduledReturnAt(LocalDate.of(2026, 11, 15).atTime(10, 0))
                .status(RentalStatus.APPROVED)
                .dailyRate(new BigDecimal("100.00"))
                .totalDays(5L)
                .totalPrice(GROSS_AMOUNT)
                .build();

        return entityManager.persistAndFlush(rental);
    }

    private Rental saveAdditionalRental(Rental existingRental) {
        Rental rental = Rental.builder()
                .car(existingRental.getCar())
                .renter(existingRental.getRenter())
                .startDate(LocalDate.of(2026, 12, 10))
                .endDate(LocalDate.of(2026, 12, 15))
                .scheduledPickupAt(LocalDate.of(2026, 12, 10).atTime(14, 0))
                .scheduledReturnAt(LocalDate.of(2026, 12, 15).atTime(10, 0))
                .status(RentalStatus.APPROVED)
                .dailyRate(new BigDecimal("100.00"))
                .totalDays(5L)
                .totalPrice(GROSS_AMOUNT)
                .build();

        return entityManager.persistAndFlush(rental);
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

    private Car saveCar(User owner) {
        Car car = Car.builder()
                .owner(owner)
                .brand("Test brand")
                .model("Payment car")
                .category("Sedan")
                .mileage(10_000)
                .seatingCapacity(5)
                .firstRegistration(LocalDate.of(2020, 1, 1))
                .numberOfDoors(4)
                .fuelType(FuelType.PETROL)
                .transmission(Transmission.MANUAL)
                .fuelConsumption(6.0)
                .dailyRate(new BigDecimal("100.00"))
                .additionalFeatures(Map.of())
                .location(Address.builder()
                        .country("Macedonia")
                        .city("Skopje")
                        .build())
                .build();

        return entityManager.persistAndFlush(car);
    }
}
