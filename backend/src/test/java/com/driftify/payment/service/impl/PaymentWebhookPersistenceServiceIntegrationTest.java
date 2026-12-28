package com.driftify.payment.service.impl;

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
import com.driftify.payment.repository.PaymentRepository;
import com.driftify.payment.repository.ProcessedPaymentWebhookEventRepository;
import com.driftify.payment.gateway.PaymentWebhookEvent;
import com.driftify.payment.gateway.PaymentWebhookEventType;
import com.driftify.payment.gateway.ProviderPaymentSnapshot;
import com.driftify.payment.gateway.ProviderPaymentStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers
@Import({
        PaymentWebhookPersistenceService.class,
        PaymentWebhookPersistenceServiceIntegrationTest.ClockConfiguration.class
})
class PaymentWebhookPersistenceServiceIntegrationTest {

    private static final String PROVIDER_PAYMENT_ID = "pi_webhook_integration";
    private static final String PROVIDER_EVENT_ID = "evt_webhook_integration";
    private static final Instant CURRENT_INSTANT = Instant.parse("2035-11-07T12:00:00Z");
    private static final LocalDateTime CURRENT_TIME = LocalDateTime.ofInstant(CURRENT_INSTANT, ZoneOffset.UTC);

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

    @Autowired
    private ProcessedPaymentWebhookEventRepository processedEventRepository;

    @Autowired
    private PaymentWebhookPersistenceService paymentWebhookPersistenceService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void shouldPersistSuccessfulWebhookUpdateAndReceipt() {
        Payment payment = savePayment();

        paymentWebhookPersistenceService.processPaymentUpdate(
                createEvent(),
                createSucceededSnapshot()
        );

        entityManager.flush();
        entityManager.clear();

        Payment updatedPayment = paymentRepository
                .findById(payment.getId())
                .orElseThrow();

        assertAll(
                () -> assertEquals(PaymentState.SUCCEEDED, updatedPayment.getStatus()),
                () -> assertEquals(CURRENT_TIME, updatedPayment.getStatusUpdatedAt()),
                () -> assertEquals(CURRENT_TIME, updatedPayment.getPaidAt()),
                () -> assertTrue(processedEventRepository.existsByProviderAndProviderEventId(
                        PaymentProvider.STRIPE,
                        PROVIDER_EVENT_ID
                )),
                () -> assertEquals(1L, processedEventRepository.count())
        );
    }

    @Test
    void shouldProcessSameWebhookEventOnlyOnce() {
        Payment payment = savePayment();
        PaymentWebhookEvent event = createEvent();
        ProviderPaymentSnapshot snapshot = createSucceededSnapshot();

        paymentWebhookPersistenceService.processPaymentUpdate(event, snapshot);

        paymentWebhookPersistenceService.processPaymentUpdate(event, snapshot);

        entityManager.flush();
        entityManager.clear();

        Payment updatedPayment = paymentRepository
                .findById(payment.getId())
                .orElseThrow();

        assertAll(
                () -> assertEquals(PaymentState.SUCCEEDED, updatedPayment.getStatus()),
                () -> assertEquals(CURRENT_TIME, updatedPayment.getStatusUpdatedAt()),
                () -> assertEquals(CURRENT_TIME, updatedPayment.getPaidAt()),
                () -> assertEquals(1L, processedEventRepository.count())
        );
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void shouldProcessConcurrentDuplicateWebhookOnlyOnce() throws Exception {
        Long paymentId = transactionTemplate.execute(status -> savePayment().getId());
        PaymentWebhookEvent event = createEvent();
        ProviderPaymentSnapshot snapshot = createSucceededSnapshot();

        CountDownLatch workersReady = new CountDownLatch(2);
        CountDownLatch startProcessing = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<?> firstProcessing = executor.submit(() -> {
                workersReady.countDown();
                await(startProcessing);
                paymentWebhookPersistenceService.processPaymentUpdate(event, snapshot);
            });

            Future<?> secondProcessing = executor.submit(() -> {
                workersReady.countDown();
                await(startProcessing);
                paymentWebhookPersistenceService.processPaymentUpdate(event, snapshot);
            });

            assertTrue(workersReady.await(5, TimeUnit.SECONDS));

            startProcessing.countDown();

            firstProcessing.get(10, TimeUnit.SECONDS);
            secondProcessing.get(10, TimeUnit.SECONDS);

            Payment updatedPayment = transactionTemplate.execute(status -> paymentRepository
                    .findById(paymentId)
                    .orElseThrow());

            Long processedEventCount = transactionTemplate.execute(status -> processedEventRepository.count());

            assertAll(
                    () -> assertNotNull(updatedPayment),
                    () -> assertEquals(PaymentState.SUCCEEDED, updatedPayment.getStatus()),
                    () -> assertEquals(CURRENT_TIME, updatedPayment.getStatusUpdatedAt()),
                    () -> assertEquals(CURRENT_TIME, updatedPayment.getPaidAt()),
                    () -> assertEquals(1L, processedEventCount)
            );
        } finally {
            executor.shutdownNow();
            deleteCommittedFixture();
        }
    }

    private void deleteCommittedFixture() {
        transactionTemplate.executeWithoutResult(status -> entityManager
                .getEntityManager()
                .createNativeQuery("TRUNCATE TABLE users RESTART IDENTITY CASCADE")
                .executeUpdate());
    }

    private Payment savePayment() {
        Rental rental = saveRental();
        LocalDateTime initiatedAt = CURRENT_TIME.minusHours(1);

        Payment payment = Payment.builder()
                .rental(rental)
                .status(PaymentState.REQUIRES_PAYMENT)
                .currency(PaymentCurrency.EUR)
                .provider(PaymentProvider.STRIPE)
                .providerPaymentId(PROVIDER_PAYMENT_ID)
                .paymentInitiatedAt(initiatedAt)
                .grossAmount(new BigDecimal("500.00"))
                .platformFeeAmount(new BigDecimal("50.00"))
                .ownerAmount(new BigDecimal("450.00"))
                .refundedAmount(BigDecimal.ZERO)
                .paymentDueAt(initiatedAt.plusHours(24))
                .statusUpdatedAt(initiatedAt)
                .build();

        return entityManager.persistAndFlush(payment);
    }

    private Rental saveRental() {
        User owner = saveUser(
                "webhook_service_owner",
                "webhook-service-owner@driftify.com",
                "+38970000401"
        );

        User renter = saveUser(
                "webhook_service_renter",
                "webhook-service-renter@driftify.com",
                "+38970000402"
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
                .model("Webhook service car")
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

    private PaymentWebhookEvent createEvent() {
        return new PaymentWebhookEvent(
                PROVIDER_EVENT_ID,
                PaymentProvider.STRIPE,
                PaymentWebhookEventType.SUCCEEDED,
                PROVIDER_PAYMENT_ID,
                CURRENT_INSTANT.minusSeconds(30)
        );
    }

    private ProviderPaymentSnapshot createSucceededSnapshot() {
        return new ProviderPaymentSnapshot(
                PaymentProvider.STRIPE,
                PROVIDER_PAYMENT_ID,
                ProviderPaymentStatus.SUCCEEDED,
                50000L,
                50000L,
                "eur"
        );
    }

    private void await(CountDownLatch latch) {
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out while coordinating concurrent webhook processing");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Concurrent webhook processing was interrupted", exception);
        }
    }

    @TestConfiguration
    static class ClockConfiguration {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(
                    CURRENT_INSTANT,
                    ZoneOffset.UTC
            );
        }
    }
}
