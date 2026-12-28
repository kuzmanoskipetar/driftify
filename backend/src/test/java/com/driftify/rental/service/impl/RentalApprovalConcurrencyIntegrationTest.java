package com.driftify.rental.service.impl;

import com.driftify.car.listing.service.impl.CarValidationServiceImpl;
import com.driftify.car.availability.service.impl.CarAvailabilityServiceImpl;
import com.driftify.car.availability.service.impl.CarAvailabilityValidationServiceImpl;
import com.driftify.config.ModelMapperConfig;
import com.driftify.payment.config.PaymentConfig;
import com.driftify.rental.exception.InvalidStatusUpdateException;
import com.driftify.car.listing.model.Car;
import com.driftify.payment.model.Payment;
import com.driftify.rental.model.Rental;
import com.driftify.user.model.User;
import com.driftify.rental.dto.RentalStatusResponseDTO;
import com.driftify.rental.dto.RentalStatusUpdateDTO;
import com.driftify.car.listing.model.embedded.Address;
import com.driftify.car.listing.model.enumeration.FuelType;
import com.driftify.payment.model.enumeration.PaymentStatus;
import com.driftify.payment.model.enumeration.PaymentState;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.car.listing.model.enumeration.Transmission;
import com.driftify.car.availability.repository.CarAvailabilityRepository;
import com.driftify.car.listing.repository.CarRepository;
import com.driftify.payment.repository.PaymentRepository;
import com.driftify.rental.repository.RentalRepository;
import com.driftify.user.repository.UserRepository;
import com.driftify.payment.service.impl.PaymentRefundMetadataPersistenceService;
import com.driftify.payment.service.impl.PaymentServiceImpl;
import com.driftify.user.service.impl.UserValidationServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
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
import java.time.ZoneOffset;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers
@Import({
        RentalServiceImpl.class,
        PaymentServiceImpl.class,
        PaymentRefundMetadataPersistenceService.class,
        RentalStatusHistoryService.class,
        PaymentConfig.class,
        CarValidationServiceImpl.class,
        UserValidationServiceImpl.class,
        CarAvailabilityValidationServiceImpl.class,
        CarAvailabilityServiceImpl.class,
        ModelMapperConfig.class,
        RentalApprovalConcurrencyIntegrationTest.FixedClockConfiguration.class
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class RentalApprovalConcurrencyIntegrationTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2027-01-10T10:15:30Z");

    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("driftify_test")
                    .withUsername("test")
                    .withPassword("test");

    @Autowired
    private RentalServiceImpl rentalService;

    @Autowired
    private RentalRepository rentalRepository;

    @Autowired
    private CarRepository carRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CarAvailabilityRepository carAvailabilityRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void shouldSerializeOverlappingRentalApprovalsByCar() throws Exception {
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        RentalFixture fixture = createFixture(transactionTemplate);

        CountDownLatch firstTransactionLockedCar = new CountDownLatch(1);
        CountDownLatch allowFirstTransactionToContinue = new CountDownLatch(1);
        CountDownLatch secondApprovalStarted = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        Future<RentalStatusResponseDTO> firstApproval = executor.submit(() ->
                transactionTemplate.execute(status -> {
                    carRepository.findActiveCarByIdForUpdate(fixture.carId()).orElseThrow();

                    firstTransactionLockedCar.countDown();
                    await(allowFirstTransactionToContinue);

                    return rentalService.updateRentalStatus(
                            fixture.firstRentalId(),
                            fixture.ownerId(),
                            approvalRequest()
                    );
                })
        );

        await(firstTransactionLockedCar);

        Future<ApprovalAttempt> secondApproval = executor.submit(() -> {
            secondApprovalStarted.countDown();

            try {
                RentalStatusResponseDTO response = rentalService.updateRentalStatus(
                        fixture.secondRentalId(),
                        fixture.ownerId(),
                        approvalRequest()
                );

                return new ApprovalAttempt(response, null);
            } catch (RuntimeException exception) {
                return new ApprovalAttempt(null, exception);
            }
        });

        await(secondApprovalStarted);

        try {
            assertThrows(
                    TimeoutException.class,
                    () -> secondApproval.get(300, TimeUnit.MILLISECONDS)
            );

            allowFirstTransactionToContinue.countDown();

            RentalStatusResponseDTO firstResponse = firstApproval.get(10, TimeUnit.SECONDS);
            ApprovalAttempt secondResult = secondApproval.get(10, TimeUnit.SECONDS);

            Rental firstRental = rentalRepository.findById(fixture.firstRentalId()).orElseThrow();
            Rental secondRental = rentalRepository.findById(fixture.secondRentalId()).orElseThrow();
            Payment payment = paymentRepository.findByRentalId(fixture.firstRentalId()).orElseThrow();

            assertAll(
                    () -> assertEquals(RentalStatus.APPROVED, firstResponse.getNewStatus()),
                    () -> assertEquals(RentalStatus.APPROVED, firstRental.getStatus()),
                    () -> assertEquals(RentalStatus.UNAVAILABLE, secondRental.getStatus()),
                    () -> assertEquals(5L, carAvailabilityRepository.count()),
                    () -> assertEquals(1L, paymentRepository.count()),
                    () -> assertEquals(PaymentState.REQUIRES_PAYMENT, payment.getStatus()),
                    () -> assertEquals(new BigDecimal("250.00"), payment.getGrossAmount()),
                    () -> assertEquals(new BigDecimal("25.00"), payment.getPlatformFeeAmount()),
                    () -> assertEquals(new BigDecimal("225.00"), payment.getOwnerAmount()),
                    () -> assertNotNull(secondResult.failure()),
                    () -> assertInstanceOf(
                            InvalidStatusUpdateException.class,
                            secondResult.failure()
                    ),
                    () -> assertEquals(
                            "Cannot transition from UNAVAILABLE to APPROVED. Allowed transitions: []",
                            secondResult.failure().getMessage()
                    )
            );
        } finally {
            allowFirstTransactionToContinue.countDown();
            executor.shutdownNow();
        }
    }

    private RentalFixture createFixture(TransactionTemplate transactionTemplate) {
        return transactionTemplate.execute(status -> {
            User owner = saveUser(
                    "concurrency_owner",
                    "concurrency-owner@driftify.com",
                    "+38970000601"
            );
            User firstRenter = saveUser(
                    "first_concurrency_renter",
                    "first-concurrency-renter@driftify.com",
                    "+38970000602"
            );
            User secondRenter = saveUser(
                    "second_concurrency_renter",
                    "second-concurrency-renter@driftify.com",
                    "+38970000603"
            );

            Car car = saveCar(owner);

            Rental firstRental = saveRental(
                    car,
                    firstRenter,
                    LocalDate.of(2027, 8, 10),
                    LocalDate.of(2027, 8, 15)
            );
            Rental secondRental = saveRental(
                    car,
                    secondRenter,
                    LocalDate.of(2027, 8, 12),
                    LocalDate.of(2027, 8, 17)
            );

            return new RentalFixture(
                    owner.getId(),
                    car.getId(),
                    firstRental.getId(),
                    secondRental.getId()
            );
        });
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

        return userRepository.saveAndFlush(user);
    }

    private Car saveCar(User owner) {
        Car car = Car.builder()
                .owner(owner)
                .brand("Toyota")
                .model("Corolla")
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

        return carRepository.saveAndFlush(car);
    }

    private Rental saveRental(
            Car car,
            User renter,
            LocalDate startDate,
            LocalDate endDate
    ) {
        Rental rental = Rental.builder()
                .car(car)
                .renter(renter)
                .startDate(startDate)
                .endDate(endDate)
                .scheduledPickupAt(startDate.atTime(14, 0))
                .scheduledReturnAt(endDate.atTime(10, 0))
                .status(RentalStatus.PENDING)
                .dailyRate(new BigDecimal("50.00"))
                .totalDays(5L)
                .totalPrice(new BigDecimal("250.00"))
                .paymentStatus(PaymentStatus.PENDING)
                .build();

        return rentalRepository.saveAndFlush(rental);
    }

    private RentalStatusUpdateDTO approvalRequest() {
        return RentalStatusUpdateDTO.builder()
                .status(RentalStatus.APPROVED)
                .build();
    }

    private void await(CountDownLatch latch) {
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out while coordinating concurrent transactions");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Concurrency test thread was interrupted", exception);
        }
    }

    private record RentalFixture(
            Long ownerId,
            Long carId,
            Long firstRentalId,
            Long secondRentalId
    ) {
    }

    private record ApprovalAttempt(RentalStatusResponseDTO response, RuntimeException failure) {
    }

    @TestConfiguration
    static class FixedClockConfiguration {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(FIXED_INSTANT, ZoneOffset.UTC);
        }
    }
}
