package com.driftify.car.availability.repository;

import com.driftify.car.listing.model.Car;
import com.driftify.car.availability.model.CarAvailability;
import com.driftify.user.model.User;
import com.driftify.car.listing.model.embedded.Address;
import com.driftify.car.listing.model.enumeration.FuelType;
import com.driftify.car.listing.model.enumeration.Transmission;
import com.driftify.car.availability.model.enumeration.UnavailabilityReason;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers
class CarAvailabilityRepositoryTest {

    private static final LocalDate JUNE_1 = LocalDate.of(2026, 6, 1);
    private static final LocalDate JUNE_2 = LocalDate.of(2026, 6, 2);
    private static final LocalDate JUNE_3 = LocalDate.of(2026, 6, 3);
    private static final LocalDate JUNE_4 = LocalDate.of(2026, 6, 4);
    private static final LocalDate JUNE_5 = LocalDate.of(2026, 6, 5);

    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("driftify_test")
                    .withUsername("test")
                    .withPassword("test");

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private CarAvailabilityRepository availabilityRepository;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void shouldRespectInclusiveStartAndExclusiveEndWhenSearchingUnavailableDates() {
        Car car = saveCar();

        saveUnavailableDate(car, JUNE_2, UnavailabilityReason.RENTED);
        saveUnavailableDate(car, JUNE_3, UnavailabilityReason.MAINTENANCE);

        Long carId = car.getId();

        assertAll(
                () -> assertFalse(availabilityRepository.existsUnavailableDateForCarInPeriod(carId, JUNE_1, JUNE_2)),
                () -> assertTrue(availabilityRepository.existsUnavailableDateForCarInPeriod(carId, JUNE_2, JUNE_3)),
                () -> assertTrue(availabilityRepository.existsUnavailableDateForCarInPeriod(carId, JUNE_3, JUNE_4)),
                () -> assertFalse(availabilityRepository.existsUnavailableDateForCarInPeriod(carId, JUNE_4, JUNE_5)),
                () -> assertTrue(availabilityRepository.existsUnavailableDateForCarInPeriodWithReason(
                        carId, JUNE_2, JUNE_3, UnavailabilityReason.RENTED
                )),
                () -> assertFalse(availabilityRepository.existsUnavailableDateForCarInPeriodWithReason(
                        carId, JUNE_2, JUNE_3, UnavailabilityReason.MAINTENANCE
                ))
        );
    }

    @Test
    void shouldDeleteOnlyMatchingReasonInsideHalfOpenPeriod() {
        Car car = saveCar();

        saveUnavailableDate(car, JUNE_1, UnavailabilityReason.RENTED);
        saveUnavailableDate(car, JUNE_2, UnavailabilityReason.RENTED);
        saveUnavailableDate(car, JUNE_3, UnavailabilityReason.MAINTENANCE);
        saveUnavailableDate(car, JUNE_4, UnavailabilityReason.RENTED);

        Long carId = car.getId();

        availabilityRepository.deleteUnavailableDatesForCarInPeriodWithReason(
                carId,
                JUNE_2,
                JUNE_4,
                UnavailabilityReason.RENTED
        );

        assertAll(
                () -> assertTrue(availabilityRepository.existsUnavailableDateForCarInPeriodWithReason(
                        carId, JUNE_1, JUNE_2, UnavailabilityReason.RENTED
                )),
                () -> assertFalse(availabilityRepository.existsUnavailableDateForCarInPeriodWithReason(
                        carId, JUNE_2, JUNE_3, UnavailabilityReason.RENTED
                )),
                () -> assertTrue(availabilityRepository.existsUnavailableDateForCarInPeriodWithReason(
                        carId, JUNE_3, JUNE_4, UnavailabilityReason.MAINTENANCE
                )),
                () -> assertTrue(availabilityRepository.existsUnavailableDateForCarInPeriodWithReason(
                        carId, JUNE_4, JUNE_5, UnavailabilityReason.RENTED
                ))
        );
    }

    @Test
    void shouldDeleteDatesInsidePeriodWhilePreservingExcludedReason() {
        Car car = saveCar();

        saveUnavailableDate(car, JUNE_2, UnavailabilityReason.RENTED);
        saveUnavailableDate(car, JUNE_3, UnavailabilityReason.MAINTENANCE);
        saveUnavailableDate(car, JUNE_4, UnavailabilityReason.PERSONAL_USE);

        Long carId = car.getId();

        availabilityRepository.deleteUnavailableDatesForCarInPeriodExcludingReason(
                carId,
                JUNE_2,
                JUNE_4,
                UnavailabilityReason.RENTED
        );

        assertAll(
                () -> assertTrue(availabilityRepository.existsUnavailableDateForCarInPeriodWithReason(
                        carId, JUNE_2, JUNE_3, UnavailabilityReason.RENTED
                )),
                () -> assertFalse(availabilityRepository.existsUnavailableDateForCarInPeriodWithReason(
                        carId, JUNE_3, JUNE_4, UnavailabilityReason.MAINTENANCE
                )),
                () -> assertTrue(availabilityRepository.existsUnavailableDateForCarInPeriodWithReason(
                        carId, JUNE_4, JUNE_5, UnavailabilityReason.PERSONAL_USE
                ))
        );
    }

    @Test
    void shouldDeleteOnlyUnavailableDatesBeforeToday() {
        Car car = saveCar();

        saveUnavailableDate(car, JUNE_2, UnavailabilityReason.MAINTENANCE);
        saveUnavailableDate(car, JUNE_3, UnavailabilityReason.PERSONAL_USE);

        Long carId = car.getId();

        availabilityRepository.deleteByUnavailableDateBefore(JUNE_3);

        assertAll(
                () -> assertFalse(availabilityRepository.existsUnavailableDateForCarInPeriod(
                        carId, JUNE_2, JUNE_3
                )),
                () -> assertTrue(availabilityRepository.existsUnavailableDateForCarInPeriod(
                        carId, JUNE_3, JUNE_4
                ))
        );
    }

    private Car saveCar() {
        User owner = User.builder()
                .username("availability_owner")
                .firstName("First")
                .lastName("Owner")
                .password("password")
                .email("availability-owner@driftify.com")
                .phoneNumber("+38970000001")
                .build();

        entityManager.persistAndFlush(owner);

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

        return entityManager.persistAndFlush(car);
    }

    private void saveUnavailableDate(Car car, LocalDate date, UnavailabilityReason reason) {
        CarAvailability availability = CarAvailability.builder()
                .car(car)
                .unavailableDate(date)
                .reason(reason)
                .build();

        entityManager.persistAndFlush(availability);
    }
}
