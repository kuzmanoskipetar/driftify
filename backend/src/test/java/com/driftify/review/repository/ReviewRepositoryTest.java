package com.driftify.review.repository;

import com.driftify.car.listing.model.Car;
import com.driftify.review.model.CarReview;
import com.driftify.rental.model.Rental;
import com.driftify.review.model.RenterReview;
import com.driftify.user.model.User;
import com.driftify.car.listing.model.embedded.Address;
import com.driftify.car.listing.model.enumeration.FuelType;
import com.driftify.payment.model.enumeration.PaymentStatus;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.car.listing.model.enumeration.Transmission;
import com.driftify.review.repository.projection.RatingStats;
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
import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers
class ReviewRepositoryTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("driftify_test")
                    .withUsername("test")
                    .withPassword("test");

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private CarReviewRepository carReviewRepository;

    @Autowired
    private RenterReviewRepository renterReviewRepository;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void shouldAggregateCarAndOwnerRatingStatistics() {
        User owner = saveUser("rating_owner", "rating-owner@driftify.com", "+38970000011");
        User renter = saveUser("car_reviewer", "car-reviewer@driftify.com", "+38970000012");

        Car firstCar = saveCar(owner, "Corolla");
        Car secondCar = saveCar(owner, "Yaris");

        Rental firstRental = saveRental(firstCar, renter, LocalDate.of(2026, 6, 1));
        Rental secondRental = saveRental(firstCar, renter, LocalDate.of(2026, 6, 10));
        Rental thirdRental = saveRental(secondCar, renter, LocalDate.of(2026, 6, 20));

        saveCarReview(firstRental, renter, 5);
        saveCarReview(secondRental, renter, 3);
        saveCarReview(thirdRental, renter, 1);

        RatingStats carStatistics = carReviewRepository.findRatingStatsByCarId(firstCar.getId());
        RatingStats ownerStatistics = carReviewRepository.findRatingStatsByOwnerId(owner.getId());

        assertAll(
                () -> assertEquals(4.0, carStatistics.getAverageRating()),
                () -> assertEquals(2L, carStatistics.getReviewCount()),
                () -> assertEquals(3.0, ownerStatistics.getAverageRating()),
                () -> assertEquals(3L, ownerStatistics.getReviewCount())
        );
    }

    @Test
    void shouldAggregateOnlyReviewsForSelectedRenter() {
        User firstOwner = saveUser("first_review_owner", "first-review-owner@driftify.com", "+38970000021");
        User secondOwner = saveUser("second_review_owner", "second-review-owner@driftify.com", "+38970000022");
        User firstRenter = saveUser("first_review_renter", "first-review-renter@driftify.com", "+38970000023");
        User secondRenter = saveUser("second_review_renter", "second-review-renter@driftify.com", "+38970000024");

        Car firstCar = saveCar(firstOwner, "Civic");
        Car secondCar = saveCar(secondOwner, "Focus");

        Rental firstRental = saveRental(firstCar, firstRenter, LocalDate.of(2026, 7, 1));
        Rental secondRental = saveRental(secondCar, firstRenter, LocalDate.of(2026, 7, 10));
        Rental unrelatedRental = saveRental(firstCar, secondRenter, LocalDate.of(2026, 7, 20));

        saveRenterReview(firstRental, firstOwner, 5);
        saveRenterReview(secondRental, secondOwner, 3);
        saveRenterReview(unrelatedRental, firstOwner, 1);

        RatingStats renterStatistics = renterReviewRepository.findRatingStatsByRenterId(firstRenter.getId());

        assertAll(
                () -> assertEquals(4.0, renterStatistics.getAverageRating()),
                () -> assertEquals(2L, renterStatistics.getReviewCount())
        );
    }

    @Test
    void shouldRejectSecondCarReviewForSameRental() {
        User owner = saveUser("car_unique_owner", "car-unique-owner@driftify.com", "+38970000031");
        User renter = saveUser("car_unique_renter", "car-unique-renter@driftify.com", "+38970000032");

        Car car = saveCar(owner, "Golf");
        Rental rental = saveRental(car, renter, LocalDate.of(2026, 8, 1));

        saveCarReview(rental, renter, 5);

        CarReview duplicateReview = CarReview.builder()
                .rental(rental)
                .reviewer(renter)
                .rating(4)
                .comment("Second review for the same rental")
                .build();

        assertThrows(
                DataIntegrityViolationException.class,
                () -> carReviewRepository.saveAndFlush(duplicateReview)
        );
    }

    @Test
    void shouldRejectSecondRenterReviewForSameRental() {
        User owner = saveUser("renter_unique_owner", "renter-unique-owner@driftify.com", "+38970000041");
        User renter = saveUser("renter_unique_renter", "renter-unique-renter@driftify.com", "+38970000042");

        Car car = saveCar(owner, "Octavia");
        Rental rental = saveRental(car, renter, LocalDate.of(2026, 9, 1));

        saveRenterReview(rental, owner, 5);

        RenterReview duplicateReview = RenterReview.builder()
                .rental(rental)
                .reviewer(owner)
                .rating(4)
                .comment("Second renter review for the same rental")
                .build();

        assertThrows(
                DataIntegrityViolationException.class,
                () -> renterReviewRepository.saveAndFlush(duplicateReview)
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

    private Rental saveRental(Car car, User renter, LocalDate startDate) {
        Rental rental = Rental.builder()
                .car(car)
                .renter(renter)
                .startDate(startDate)
                .endDate(startDate.plusDays(2))
                .scheduledPickupAt(startDate.atTime(14, 0))
                .scheduledReturnAt(startDate.plusDays(2).atTime(10, 0))
                .status(RentalStatus.COMPLETED)
                .dailyRate(new BigDecimal("50.00"))
                .totalDays(2L)
                .totalPrice(new BigDecimal("100.00"))
                .paymentStatus(PaymentStatus.COMPLETED)
                .build();

        return entityManager.persistAndFlush(rental);
    }

    private void saveCarReview(Rental rental, User reviewer, int rating) {
        CarReview review = CarReview.builder()
                .rental(rental)
                .reviewer(reviewer)
                .rating(rating)
                .comment("Car review")
                .build();

        entityManager.persistAndFlush(review);
    }

    private void saveRenterReview(Rental rental, User reviewer, int rating) {
        RenterReview review = RenterReview.builder()
                .rental(rental)
                .reviewer(reviewer)
                .rating(rating)
                .comment("Renter review")
                .build();

        entityManager.persistAndFlush(review);
    }
}
