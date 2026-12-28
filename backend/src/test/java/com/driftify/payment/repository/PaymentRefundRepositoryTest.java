package com.driftify.payment.repository;

import com.driftify.car.listing.model.Car;
import com.driftify.car.listing.model.enumeration.FuelType;
import com.driftify.car.listing.model.enumeration.Transmission;
import com.driftify.payment.model.Payment;
import com.driftify.payment.model.PaymentRefund;
import com.driftify.car.listing.model.embedded.Address;
import com.driftify.payment.model.enumeration.PaymentCurrency;
import com.driftify.payment.model.enumeration.PaymentProvider;
import com.driftify.payment.model.enumeration.PaymentState;
import com.driftify.payment.model.enumeration.RefundState;
import com.driftify.rental.model.Rental;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.payment.service.PaymentRefundRecoveryCandidate;
import com.driftify.payment.service.PaymentRefundReconciliationCandidate;
import com.driftify.user.model.User;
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
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers
class PaymentRefundRepositoryTest {

    private static final String PROVIDER_REFUND_ID = "re_driftify_test";
    private static final BigDecimal REFUND_AMOUNT = new BigDecimal("500.00");

    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("driftify_test")
                    .withUsername("test")
                    .withPassword("test");

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private PaymentRefundRepository paymentRefundRepository;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void shouldPersistRequestedRefundWithoutProviderReference() {
        Payment payment = savePayment();
        LocalDateTime statusUpdatedAt = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);

        PaymentRefund savedRefund = paymentRefundRepository.saveAndFlush(
                buildRefund(
                        payment,
                        null,
                        RefundState.REQUESTED,
                        statusUpdatedAt,
                        null
                )
        );

        entityManager.clear();

        PaymentRefund foundRefund = paymentRefundRepository
                .findById(savedRefund.getId())
                .orElseThrow();

        assertAll(
                () -> assertNotNull(foundRefund.getId()),
                () -> assertEquals(payment.getId(), foundRefund.getPayment().getId()),
                () -> assertEquals(PaymentProvider.STRIPE, foundRefund.getProvider()),
                () -> assertNull(foundRefund.getProviderRefundId()),
                () -> assertEquals(RefundState.REQUESTED, foundRefund.getStatus()),
                () -> assertEquals(0, REFUND_AMOUNT.compareTo(foundRefund.getAmount())),
                () -> assertEquals(PaymentCurrency.EUR, foundRefund.getCurrency()),
                () -> assertNotNull(foundRefund.getInitiatedAt()),
                () -> assertEquals(statusUpdatedAt, foundRefund.getStatusUpdatedAt()),
                () -> assertNull(foundRefund.getCompletedAt()),
                () -> assertEquals(0L, foundRefund.getVersion())
        );
    }

    @Test
    void shouldFindRefundByProviderReference() {
        Payment payment = savePayment();
        LocalDateTime statusUpdatedAt = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);

        PaymentRefund savedRefund = paymentRefundRepository.saveAndFlush(
                buildRefund(
                        payment,
                        PROVIDER_REFUND_ID,
                        RefundState.PENDING,
                        statusUpdatedAt,
                        null
                )
        );

        entityManager.clear();

        PaymentRefund foundRefund = paymentRefundRepository
                .findByProviderAndProviderRefundId(
                        PaymentProvider.STRIPE,
                        PROVIDER_REFUND_ID
                )
                .orElseThrow();

        assertEquals(savedRefund.getId(), foundRefund.getId());
    }

    @Test
    void shouldFindRequestedRefundRecoveryCandidate() {
        Payment payment = savePayment();
        LocalDateTime statusUpdatedAt = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);

        PaymentRefund savedRefund = paymentRefundRepository.saveAndFlush(
                buildRefund(
                        payment,
                        null,
                        RefundState.REQUESTED,
                        statusUpdatedAt,
                        null
                )
        );

        entityManager.clear();

        PaymentRefundRecoveryCandidate candidate = paymentRefundRepository
                .findRecoveryCandidates(
                        LocalDateTime.now().plusMinutes(1),
                        PageRequest.of(0, 10)
                )
                .stream()
                .filter(recoveryCandidate -> recoveryCandidate.refundId().equals(savedRefund.getId()))
                .findFirst()
                .orElseThrow();

        assertAll(
                () -> assertEquals(savedRefund.getId(), candidate.refundId()),
                () -> assertEquals(payment.getId(), candidate.paymentId())
        );
    }

    @Test
    void shouldFindPendingRefundReconciliationCandidate() {
        Payment payment = savePayment();
        LocalDateTime statusUpdatedAt = LocalDateTime.now()
                .minusMinutes(10)
                .truncatedTo(ChronoUnit.MICROS);

        PaymentRefund savedRefund = paymentRefundRepository.saveAndFlush(
                buildRefund(
                        payment,
                        PROVIDER_REFUND_ID,
                        RefundState.PENDING,
                        statusUpdatedAt,
                        null
                )
        );

        entityManager.clear();

        PaymentRefundReconciliationCandidate candidate = paymentRefundRepository
                .findReconciliationCandidates(
                        LocalDateTime.now().minusMinutes(5),
                        PageRequest.of(0, 10)
                )
                .stream()
                .filter(reconciliationCandidate -> reconciliationCandidate.refundId().equals(savedRefund.getId()))
                .findFirst()
                .orElseThrow();

        assertAll(
                () -> assertEquals(savedRefund.getId(), candidate.refundId()),
                () -> assertEquals(payment.getId(), candidate.paymentId()),
                () -> assertEquals(PROVIDER_REFUND_ID, candidate.providerRefundId())
        );
    }

    @Test
    void shouldRejectDuplicateProviderRefundReference() {
        Payment payment = savePayment();
        LocalDateTime statusUpdatedAt = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);

        paymentRefundRepository.saveAndFlush(
                buildRefund(
                        payment,
                        PROVIDER_REFUND_ID,
                        RefundState.PENDING,
                        statusUpdatedAt,
                        null
                )
        );

        PaymentRefund duplicateRefund = buildRefund(
                payment,
                PROVIDER_REFUND_ID,
                RefundState.PENDING,
                statusUpdatedAt,
                null
        );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> paymentRefundRepository.saveAndFlush(duplicateRefund)
        );
    }

    @Test
    void shouldAllowMultipleRefundRecordsForSamePayment() {
        Payment payment = savePayment();
        LocalDateTime statusUpdatedAt = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);

        PaymentRefund firstRefund = paymentRefundRepository.saveAndFlush(
                buildRefund(
                        payment,
                        null,
                        RefundState.REQUESTED,
                        statusUpdatedAt,
                        null
                )
        );

        PaymentRefund secondRefund = paymentRefundRepository.saveAndFlush(
                buildRefund(
                        payment,
                        null,
                        RefundState.REQUESTED,
                        statusUpdatedAt.plusMinutes(1),
                        null
                )
        );

        assertNotEquals(firstRefund.getId(), secondRefund.getId());
    }

    @Test
    void shouldCalculateRefundAmountForSelectedStatuses() {
        Payment payment = savePayment();
        LocalDateTime statusUpdatedAt = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);

        paymentRefundRepository.saveAndFlush(
                buildRefund(
                        payment,
                        null,
                        RefundState.REQUESTED,
                        statusUpdatedAt,
                        null
                )
        );

        paymentRefundRepository.saveAndFlush(
                buildRefund(
                        payment,
                        "re_pending_refund",
                        RefundState.PENDING,
                        statusUpdatedAt,
                        null
                )
        );

        paymentRefundRepository.saveAndFlush(
                buildRefund(
                        payment,
                        "re_failed_refund",
                        RefundState.FAILED,
                        statusUpdatedAt,
                        statusUpdatedAt
                )
        );

        BigDecimal refundAmount = paymentRefundRepository.calculateRefundAmountByStatuses(
                payment.getId(),
                Set.of(
                        RefundState.REQUESTED,
                        RefundState.PENDING,
                        RefundState.REQUIRES_ACTION
                )
        );

        assertEquals(
                0,
                new BigDecimal("1000.00").compareTo(refundAmount)
        );
    }

    @Test
    void shouldRejectBlankProviderRefundReference() {
        Payment payment = savePayment();
        LocalDateTime statusUpdatedAt = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);

        PaymentRefund refund = buildRefund(
                payment,
                " ",
                RefundState.PENDING,
                statusUpdatedAt,
                null
        );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> paymentRefundRepository.saveAndFlush(refund)
        );
    }

    @Test
    void shouldRejectCompletedRefundWithoutCompletionTimestamp() {
        Payment payment = savePayment();
        LocalDateTime statusUpdatedAt = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);

        PaymentRefund refund = buildRefund(
                payment,
                PROVIDER_REFUND_ID,
                RefundState.SUCCEEDED,
                statusUpdatedAt,
                null
        );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> paymentRefundRepository.saveAndFlush(refund)
        );
    }

    private PaymentRefund buildRefund(
            Payment payment,
            String providerRefundId,
            RefundState status,
            LocalDateTime statusUpdatedAt,
            LocalDateTime completedAt
    ) {
        return PaymentRefund.builder()
                .payment(payment)
                .provider(PaymentProvider.STRIPE)
                .providerRefundId(providerRefundId)
                .status(status)
                .amount(REFUND_AMOUNT)
                .currency(PaymentCurrency.EUR)
                .statusUpdatedAt(statusUpdatedAt)
                .completedAt(completedAt)
                .build();
    }

    private Payment savePayment() {
        Rental rental = saveRental();
        LocalDateTime initiatedAt = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);

        Payment payment = Payment.builder()
                .rental(rental)
                .status(PaymentState.SUCCEEDED)
                .currency(PaymentCurrency.EUR)
                .provider(PaymentProvider.STRIPE)
                .providerPaymentId("pi_refund_test")
                .paymentInitiatedAt(initiatedAt)
                .grossAmount(new BigDecimal("500.00"))
                .platformFeeAmount(new BigDecimal("50.00"))
                .ownerAmount(new BigDecimal("450.00"))
                .refundedAmount(BigDecimal.ZERO)
                .paymentDueAt(initiatedAt.plusHours(24))
                .statusUpdatedAt(initiatedAt)
                .paidAt(initiatedAt.plusMinutes(1))
                .build();

        return entityManager.persistAndFlush(payment);
    }

    private Rental saveRental() {
        User owner = saveUser("refund_owner", "refund-owner@driftify.com", "+38970000401");
        User renter = saveUser("refund_renter", "refund-renter@driftify.com", "+38970000402");
        Car car = saveCar(owner);

        Rental rental = Rental.builder()
                .car(car)
                .renter(renter)
                .startDate(LocalDate.of(2026, 12, 10))
                .endDate(LocalDate.of(2026, 12, 15))
                .scheduledPickupAt(LocalDate.of(2026, 12, 10).atTime(14, 0))
                .scheduledReturnAt(LocalDate.of(2026, 12, 15).atTime(10, 0))
                .status(RentalStatus.APPROVED)
                .dailyRate(new BigDecimal("100.00"))
                .totalDays(5L)
                .totalPrice(new BigDecimal("500.00"))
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
                .model("Refund car")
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
