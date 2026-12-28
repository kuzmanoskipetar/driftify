package com.driftify.car.listing.repository;

import com.driftify.car.listing.model.Car;
import com.driftify.user.model.User;
import com.driftify.car.listing.model.embedded.Address;
import com.driftify.car.listing.model.enumeration.FuelType;
import com.driftify.car.listing.model.enumeration.Transmission;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers
class CarRepositoryTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("driftify_test")
                    .withUsername("test")
                    .withPassword("test");

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private CarRepository carRepository;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void shouldFindOnlyActiveCarWhenUsingActiveCarQueries() {
        User owner = saveUser("active_car_owner", "active-car-owner@driftify.com", "+38970000401");

        Car activeCar = saveCar(owner, "Active car", null);
        Car deletedCar = saveCar(owner, "Deleted car", LocalDateTime.of(2026, 9, 1, 12, 0));

        assertAll(
                () -> assertTrue(carRepository.findByIdAndDeletedAtIsNull(activeCar.getId()).isPresent()),
                () -> assertFalse(carRepository.findByIdAndDeletedAtIsNull(deletedCar.getId()).isPresent()),
                () -> assertTrue(carRepository.findActiveCarByIdForUpdate(activeCar.getId()).isPresent()),
                () -> assertFalse(carRepository.findActiveCarByIdForUpdate(deletedCar.getId()).isPresent()),
                () -> assertTrue(carRepository.findById(deletedCar.getId()).isPresent())
        );
    }

    @Test
    void shouldAllowDeletedCarToBeLoadedForRatingUpdate() {
        User owner = saveUser("rating_car_owner", "rating-car-owner@driftify.com", "+38970000411");

        Car deletedCar = saveCar(owner, "Deleted rating car", LocalDateTime.of(2026, 9, 2, 14, 0));

        assertAll(
                () -> assertFalse(carRepository.findActiveCarByIdForUpdate(deletedCar.getId()).isPresent()),
                () -> assertTrue(carRepository.findByIdForUpdate(deletedCar.getId()).isPresent())
        );
    }

    @Test
    void shouldPaginateOnlyActiveCars() {
        User owner = saveUser("pagination_owner", "pagination-owner@driftify.com", "+38970000421");

        Car firstActiveCar = saveCar(owner, "First active car", null);
        Car secondActiveCar = saveCar(owner, "Second active car", null);
        saveCar(owner, "Deleted pagination car", LocalDateTime.of(2026, 9, 3, 10, 0));
        saveCar(owner, "Third active car", null);

        PageRequest firstPageRequest = PageRequest.of(0, 2, Sort.by("id").ascending());

        Page<Car> firstPage = carRepository.findByDeletedAtIsNull(firstPageRequest);

        assertAll(
                () -> assertEquals(2, firstPage.getContent().size()),
                () -> assertEquals(firstActiveCar.getId(), firstPage.getContent().get(0).getId()),
                () -> assertEquals(secondActiveCar.getId(), firstPage.getContent().get(1).getId()),
                () -> assertEquals(3L, firstPage.getTotalElements()),
                () -> assertEquals(2, firstPage.getTotalPages()),
                () -> assertTrue(firstPage.hasNext())
        );
    }

    @Test
    void shouldReturnAndCountOnlyActiveCarsBelongingToOwner() {
        User selectedOwner = saveUser("selected_owner", "selected-owner@driftify.com", "+38970000431");
        User unrelatedOwner = saveUser("unrelated_owner", "unrelated-owner@driftify.com", "+38970000432");

        Car firstActiveCar = saveCar(selectedOwner, "First owner car", null);
        Car secondActiveCar = saveCar(selectedOwner, "Second owner car", null);

        saveCar(selectedOwner, "Deleted owner car", LocalDateTime.of(2026, 9, 4, 16, 0));
        saveCar(unrelatedOwner, "Unrelated owner car", null);

        PageRequest pageRequest = PageRequest.of(0, 10, Sort.by("id").ascending());

        Page<Car> ownerCars = carRepository.findByOwnerIdAndDeletedAtIsNull(selectedOwner.getId(), pageRequest);

        assertAll(
                () -> assertEquals(2, ownerCars.getContent().size()),
                () -> assertEquals(firstActiveCar.getId(), ownerCars.getContent().get(0).getId()),
                () -> assertEquals(secondActiveCar.getId(), ownerCars.getContent().get(1).getId()),
                () -> assertEquals(2L, ownerCars.getTotalElements()),
                () -> assertEquals(2L, carRepository.countByOwnerIdAndDeletedAtIsNull(selectedOwner.getId()))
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

    private Car saveCar(User owner, String model, LocalDateTime deletedAt) {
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
                .deletedAt(deletedAt)
                .build();

        return entityManager.persistAndFlush(car);
    }
}
