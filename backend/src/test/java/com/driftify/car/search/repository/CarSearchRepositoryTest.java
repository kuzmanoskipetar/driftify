package com.driftify.car.search.repository;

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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers
class CarSearchRepositoryTest {

    private static final PageRequest DEFAULT_PAGE = PageRequest.of(
            0,
            10,
            Sort.by("id").ascending()
    );

    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("driftify_test")
                    .withUsername("test")
                    .withPassword("test");

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private CarSearchRepository carSearchRepository;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void shouldApplyCarAttributeAndPriceFilters() {
        User owner = saveUser("filtered_search_owner", "filtered-search-owner@driftify.com", "+38970000501");

        Car matchingCar = saveCar(
                owner,
                "BMW",
                "X5",
                "SUV",
                5,
                FuelType.DIESEL,
                Transmission.AUTOMATIC,
                new BigDecimal("100.00"),
                "Germany",
                "Munich",
                null
        );

        saveCar(
                owner,
                "Toyota",
                "Corolla",
                "Sedan",
                4,
                FuelType.PETROL,
                Transmission.MANUAL,
                new BigDecimal("45.00"),
                "Germany",
                "Berlin",
                null
        );

        Page<Car> result = carSearchRepository.searchCars(
                null,
                null,
                null,
                "bmw",
                "x5",
                "suv",
                FuelType.DIESEL.name(),
                Transmission.AUTOMATIC.name(),
                5,
                new BigDecimal("90.00"),
                new BigDecimal("110.00"),
                DEFAULT_PAGE
        );

        assertAll(
                () -> assertEquals(1, result.getContent().size()),
                () -> assertEquals(1L, result.getTotalElements()),
                () -> assertEquals(matchingCar.getId(), result.getContent().get(0).getId())
        );
    }

    @Test
    void shouldFindCarUsingFuzzyLocationSearch() {
        User owner = saveUser("location_search_owner", "location-search-owner@driftify.com", "+38970000511");

        Car munichCar = saveCar(
                owner,
                "BMW",
                "320",
                "Sedan",
                5,
                FuelType.PETROL,
                Transmission.AUTOMATIC,
                new BigDecimal("80.00"),
                "Germany",
                "Munich",
                null
        );

        saveCar(
                owner,
                "Audi",
                "A4",
                "Sedan",
                5,
                FuelType.DIESEL,
                Transmission.MANUAL,
                new BigDecimal("75.00"),
                "Germany",
                "Berlin",
                null
        );

        Page<Car> result = carSearchRepository.searchCars(
                "munih",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                DEFAULT_PAGE
        );

        assertAll(
                () -> assertEquals(1, result.getContent().size()),
                () -> assertEquals(munichCar.getId(), result.getContent().get(0).getId())
        );
    }

    @Test
    void shouldRespectHalfOpenDatesWhenFilteringAvailableCars() {
        User owner = saveUser("availability_search_owner", "availability-search-owner@driftify.com", "+38970000521");

        Car car = saveCar(
                owner,
                "Ford",
                "Focus",
                "Hatchback",
                5,
                FuelType.PETROL,
                Transmission.MANUAL,
                new BigDecimal("55.00"),
                "Macedonia",
                "Skopje",
                null
        );

        saveUnavailableDate(car, LocalDate.of(2026, 6, 3));

        Page<Car> rentalEndingOnBlockedDate = carSearchRepository.searchCars(
                null,
                LocalDate.of(2026, 6, 1),
                LocalDate.of(2026, 6, 3),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                DEFAULT_PAGE
        );

        Page<Car> rentalStartingOnBlockedDate = carSearchRepository.searchCars(
                null,
                LocalDate.of(2026, 6, 3),
                LocalDate.of(2026, 6, 4),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                DEFAULT_PAGE
        );

        assertAll(
                () -> assertEquals(1L, rentalEndingOnBlockedDate.getTotalElements()),
                () -> assertEquals(car.getId(), rentalEndingOnBlockedDate.getContent().get(0).getId()),
                () -> assertTrue(rentalStartingOnBlockedDate.isEmpty())
        );
    }

    @Test
    void shouldExcludeDeletedCarsAndReturnCorrectPaginationMetadata() {
        User owner = saveUser("paginated_search_owner", "paginated-search-owner@driftify.com", "+38970000531");

        Car firstActiveCar = saveCar(
                owner,
                "Toyota",
                "Corolla",
                "Sedan",
                5,
                FuelType.PETROL,
                Transmission.MANUAL,
                new BigDecimal("50.00"),
                "Macedonia",
                "Skopje",
                null
        );
        Car secondActiveCar = saveCar(
                owner,
                "Honda",
                "Civic",
                "Sedan",
                5,
                FuelType.PETROL,
                Transmission.MANUAL,
                new BigDecimal("55.00"),
                "Macedonia",
                "Skopje",
                null
        );
        saveCar(
                owner,
                "Volkswagen",
                "Golf",
                "Hatchback",
                5,
                FuelType.DIESEL,
                Transmission.MANUAL,
                new BigDecimal("60.00"),
                "Macedonia",
                "Skopje",
                null
        );
        saveCar(
                owner,
                "Deleted",
                "Car",
                "Sedan",
                5,
                FuelType.PETROL,
                Transmission.MANUAL,
                new BigDecimal("40.00"),
                "Macedonia",
                "Skopje",
                LocalDateTime.of(2026, 9, 10, 12, 0)
        );

        PageRequest firstPageRequest = PageRequest.of(
                0,
                2,
                Sort.by("id").ascending()
        );

        Page<Car> result = carSearchRepository.searchCars(
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                firstPageRequest
        );

        assertAll(
                () -> assertEquals(2, result.getContent().size()),
                () -> assertEquals(firstActiveCar.getId(), result.getContent().get(0).getId()),
                () -> assertEquals(secondActiveCar.getId(), result.getContent().get(1).getId()),
                () -> assertEquals(3L, result.getTotalElements()),
                () -> assertEquals(2, result.getTotalPages()),
                () -> assertTrue(result.hasNext())
        );
    }

    private User saveUser(String username, String email, String phoneNumber) {
        User user = User.builder()
                .username(username)
                .firstName("Test")
                .lastName("Owner")
                .password("password")
                .email(email)
                .phoneNumber(phoneNumber)
                .build();

        return entityManager.persistAndFlush(user);
    }

    private Car saveCar(
            User owner,
            String brand,
            String model,
            String category,
            int seatingCapacity,
            FuelType fuelType,
            Transmission transmission,
            BigDecimal dailyRate,
            String country,
            String city,
            LocalDateTime deletedAt
    ) {
        Car car = Car.builder()
                .owner(owner)
                .brand(brand)
                .model(model)
                .category(category)
                .mileage(10_000)
                .seatingCapacity(seatingCapacity)
                .firstRegistration(LocalDate.of(2020, 1, 1))
                .numberOfDoors(4)
                .fuelType(fuelType)
                .transmission(transmission)
                .fuelConsumption(6.0)
                .dailyRate(dailyRate)
                .additionalFeatures(Map.of())
                .location(Address.builder()
                        .country(country)
                        .city(city)
                        .build())
                .deletedAt(deletedAt)
                .build();

        return entityManager.persistAndFlush(car);
    }

    private void saveUnavailableDate(Car car, LocalDate unavailableDate) {
        CarAvailability availability = CarAvailability.builder()
                .car(car)
                .unavailableDate(unavailableDate)
                .reason(UnavailabilityReason.MAINTENANCE)
                .build();

        entityManager.persistAndFlush(availability);
    }
}
