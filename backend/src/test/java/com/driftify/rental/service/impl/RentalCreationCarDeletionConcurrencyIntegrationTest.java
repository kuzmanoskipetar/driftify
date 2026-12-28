package com.driftify.rental.service.impl;

import com.driftify.car.listing.service.impl.CarServiceImpl;
import com.driftify.car.listing.service.impl.CarValidationServiceImpl;
import com.driftify.car.availability.service.impl.CarAvailabilityServiceImpl;
import com.driftify.car.availability.service.impl.CarAvailabilityValidationServiceImpl;
import com.driftify.config.ModelMapperConfig;
import com.driftify.payment.config.PaymentConfig;
import com.driftify.car.listing.exception.CarNotFoundException;
import com.driftify.car.listing.mapper.CarResponseMapper;
import com.driftify.car.listing.model.Car;
import com.driftify.user.model.User;
import com.driftify.rental.dto.RentalRequestDTO;
import com.driftify.rental.dto.RentalResponseDTO;
import com.driftify.car.listing.model.embedded.Address;
import com.driftify.car.listing.model.enumeration.FuelType;
import com.driftify.car.listing.model.enumeration.Transmission;
import com.driftify.car.listing.repository.CarRepository;
import com.driftify.rental.repository.RentalRepository;
import com.driftify.user.repository.UserRepository;
import com.driftify.payment.service.impl.PaymentRefundMetadataPersistenceService;
import com.driftify.payment.service.impl.PaymentServiceImpl;
import com.driftify.user.service.impl.UserValidationServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.Pageable;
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
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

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
        CarServiceImpl.class,
        CarValidationServiceImpl.class,
        UserValidationServiceImpl.class,
        CarAvailabilityValidationServiceImpl.class,
        CarAvailabilityServiceImpl.class,
        CarResponseMapper.class,
        ModelMapperConfig.class,
        RentalCreationCarDeletionConcurrencyIntegrationTest.FixedClockConfiguration.class
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class RentalCreationCarDeletionConcurrencyIntegrationTest {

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
    private CarServiceImpl carService;

    @Autowired
    private CarRepository carRepository;

    @Autowired
    private RentalRepository rentalRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void shouldRejectRentalCreationWhenCarIsDeletedConcurrently() throws Exception {
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        RentalCreationFixture rentalScenario = createFixture(transactionTemplate);

        CountDownLatch deletionHasCarLock = new CountDownLatch(1);
        CountDownLatch allowDeletionToProceed = new CountDownLatch(1);
        CountDownLatch rentalCreationAttemptStarted = new CountDownLatch(1);

        ExecutorService carLifecycleExecutor = Executors.newFixedThreadPool(2);

        Future<Void> carDeletionFuture = carLifecycleExecutor.submit(() ->
                transactionTemplate.execute(status -> {
                    carRepository.findActiveCarByIdForUpdate(rentalScenario.carId()).orElseThrow();

                    deletionHasCarLock.countDown();
                    await(allowDeletionToProceed);

                    carService.deleteCar(rentalScenario.ownerId(), rentalScenario.carId());

                    return null;
                })
        );

        await(deletionHasCarLock);

        Future<RentalCreationResult> rentalCreationFuture = carLifecycleExecutor.submit(() -> {
            rentalCreationAttemptStarted.countDown();

            try {
                RentalResponseDTO response = rentalService.createRental(
                        rentalScenario.renterId(),
                        rentalRequestFor(rentalScenario.carId())
                );

                return new RentalCreationResult(response, null);
            } catch (RuntimeException exception) {
                return new RentalCreationResult(null, exception);
            }
        });

        await(rentalCreationAttemptStarted);

        try {
            assertThrows(
                    TimeoutException.class,
                    () -> rentalCreationFuture.get(300, TimeUnit.MILLISECONDS)
            );

            allowDeletionToProceed.countDown();

            carDeletionFuture.get(10, TimeUnit.SECONDS);
            RentalCreationResult rentalCreationResult = rentalCreationFuture.get(10, TimeUnit.SECONDS);

            Car deletedCar = carRepository.findById(rentalScenario.carId()).orElseThrow();

            assertAll(
                    () -> assertNotNull(deletedCar.getDeletedAt()),
                    () -> assertTrue(
                            rentalRepository.findByCarOwnerId(
                                    rentalScenario.ownerId(),
                                    Pageable.unpaged()
                            ).isEmpty()
                    ),
                    () -> assertNull(rentalCreationResult.response()),
                    () -> assertInstanceOf(
                            CarNotFoundException.class,
                            rentalCreationResult.failure()
                    ),
                    () -> assertEquals(
                            "Car with ID: " + rentalScenario.carId() + " does not exist",
                            rentalCreationResult.failure().getMessage()
                    )
            );
        } finally {
            allowDeletionToProceed.countDown();
            carLifecycleExecutor.shutdownNow();
        }
    }

    private RentalCreationFixture createFixture(TransactionTemplate transactionTemplate) {
        return transactionTemplate.execute(status -> {
            User owner = saveUser(
                    "deletion_concurrency_owner",
                    "deletion-concurrency-owner@driftify.com",
                    "+38970000701"
            );
            User renter = saveUser(
                    "deletion_concurrency_renter",
                    "deletion-concurrency-renter@driftify.com",
                    "+38970000702"
            );
            Car car = saveCar(owner);

            return new RentalCreationFixture(
                    owner.getId(),
                    renter.getId(),
                    car.getId()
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

    private RentalRequestDTO rentalRequestFor(Long carId) {
        return RentalRequestDTO.builder()
                .carId(carId)
                .startDate(LocalDate.of(2027, 8, 10))
                .endDate(LocalDate.of(2027, 8, 15))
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

    private record RentalCreationFixture(
            Long ownerId,
            Long renterId,
            Long carId
    ) {
    }

    private record RentalCreationResult(
            RentalResponseDTO response,
            RuntimeException failure
    ) {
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
