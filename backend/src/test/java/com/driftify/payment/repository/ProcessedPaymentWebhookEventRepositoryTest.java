package com.driftify.payment.repository;

import com.driftify.car.listing.model.Car;
import com.driftify.payment.model.Payment;
import com.driftify.payment.model.ProcessedPaymentWebhookEvent;
import com.driftify.rental.model.Rental;
import com.driftify.user.model.User;
import com.driftify.car.listing.model.embedded.Address;
import com.driftify.car.listing.model.enumeration.FuelType;
import com.driftify.payment.model.enumeration.PaymentCurrency;
import com.driftify.payment.model.enumeration.PaymentProvider;
import com.driftify.payment.model.enumeration.PaymentState;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.car.listing.model.enumeration.Transmission;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers
class ProcessedPaymentWebhookEventRepositoryTest {

    private static final String PROVIDER_EVENT_ID = "evt_driftify_test";
    private static final Instant PROCESSED_AT = Instant.parse("2026-11-06T10:15:30.123456Z");

    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("driftify_test")
                    .withUsername("test")
                    .withPassword("test");

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private ProcessedPaymentWebhookEventRepository processedEventRepository;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void shouldPersistAndReloadProcessedEvent() {
        Payment payment = savePayment();

        ProcessedPaymentWebhookEvent savedEvent = processedEventRepository.saveAndFlush(
                buildProcessedEvent(payment, PROVIDER_EVENT_ID)
        );

        entityManager.clear();

        ProcessedPaymentWebhookEvent foundEvent = processedEventRepository
                .findById(savedEvent.getId())
                .orElseThrow();

        assertAll(
                () -> assertNotNull(savedEvent.getId()),
                () -> assertEquals(savedEvent.getId(), foundEvent.getId()),
                () -> assertEquals(PaymentProvider.STRIPE, foundEvent.getProvider()),
                () -> assertEquals(PROVIDER_EVENT_ID, foundEvent.getProviderEventId()),
                () -> assertEquals(payment.getId(), foundEvent.getPayment().getId()),
                () -> assertEquals(PROCESSED_AT, foundEvent.getProcessedAt()),
                () -> assertTrue(processedEventRepository.existsByProviderAndProviderEventId(PaymentProvider.STRIPE, PROVIDER_EVENT_ID))
        );
    }

    @Test
    void shouldReturnFalseForEventThatHasNotBeenProcessed() {
        Payment payment = savePayment();

        processedEventRepository.saveAndFlush(buildProcessedEvent(payment, PROVIDER_EVENT_ID));

        entityManager.clear();

        boolean alreadyProcessed = processedEventRepository.existsByProviderAndProviderEventId(PaymentProvider.STRIPE, "evt_not_processed");

        assertFalse(alreadyProcessed);
    }

    @Test
    void shouldRejectDuplicateProviderEvent() {
        Payment payment = savePayment();

        processedEventRepository.saveAndFlush(buildProcessedEvent(payment, PROVIDER_EVENT_ID));

        ProcessedPaymentWebhookEvent duplicateEvent = buildProcessedEvent(payment, PROVIDER_EVENT_ID);

        assertThrows(
                DataIntegrityViolationException.class,
                () -> processedEventRepository.saveAndFlush(duplicateEvent)
        );
    }

    @Test
    void shouldAllowDifferentEventsForSamePayment() {
        Payment payment = savePayment();

        ProcessedPaymentWebhookEvent firstEvent = processedEventRepository.saveAndFlush(
                buildProcessedEvent(payment, "evt_processing")
        );

        ProcessedPaymentWebhookEvent secondEvent = processedEventRepository.saveAndFlush(
                buildProcessedEvent(payment, "evt_succeeded")
        );

        entityManager.clear();

        ProcessedPaymentWebhookEvent foundFirstEvent = processedEventRepository
                .findById(firstEvent.getId())
                .orElseThrow();

        ProcessedPaymentWebhookEvent foundSecondEvent = processedEventRepository
                .findById(secondEvent.getId())
                .orElseThrow();

        assertAll(
                () -> assertNotEquals(foundFirstEvent.getId(), foundSecondEvent.getId()),
                () -> assertEquals(payment.getId(), foundFirstEvent.getPayment().getId()),
                () -> assertEquals(payment.getId(), foundSecondEvent.getPayment().getId()),
                () -> assertTrue(processedEventRepository.existsByProviderAndProviderEventId(
                        PaymentProvider.STRIPE,
                        "evt_processing"
                )),
                () -> assertTrue(processedEventRepository.existsByProviderAndProviderEventId(
                        PaymentProvider.STRIPE,
                        "evt_succeeded"
                ))
        );
    }

    private ProcessedPaymentWebhookEvent buildProcessedEvent(Payment payment, String providerEventId) {
        return ProcessedPaymentWebhookEvent.builder()
                .provider(PaymentProvider.STRIPE)
                .providerEventId(providerEventId)
                .payment(payment)
                .processedAt(PROCESSED_AT)
                .build();
    }

    private Payment savePayment() {
        Rental rental = saveRental();
        LocalDateTime initiatedAt = LocalDateTime.now();

        Payment payment = Payment.builder()
                .rental(rental)
                .status(PaymentState.REQUIRES_PAYMENT)
                .currency(PaymentCurrency.EUR)
                .provider(PaymentProvider.STRIPE)
                .providerPaymentId("pi_driftify_test")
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
        User owner = saveUser("webhook_owner", "webhook-owner@driftify.com", "+38970000301");
        User renter = saveUser("webhook_renter", "webhook-renter@driftify.com", "+38970000302");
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
                .model("Webhook car")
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
