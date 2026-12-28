package com.driftify.car.image.repository;

import com.driftify.config.ModelMapperConfig;
import com.driftify.car.listing.mapper.CarResponseMapper;
import com.driftify.car.listing.model.Car;
import com.driftify.car.image.model.CarImage;
import com.driftify.user.model.User;
import com.driftify.car.listing.dto.CarResponseDTO;
import com.driftify.car.listing.model.embedded.Address;
import com.driftify.car.listing.model.enumeration.FuelType;
import com.driftify.car.listing.model.enumeration.Transmission;
import com.driftify.car.image.repository.CarImageRepository;
import com.driftify.car.listing.repository.CarRepository;
import com.driftify.car.image.repository.projection.CarImageMetadataProjection;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

@DataJpaTest(
        showSql = false,
        properties = "logging.level.org.hibernate.engine.internal.StatisticalLoggingSessionEventListener=OFF"
)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers
@Import({
        CarResponseMapper.class,
        ModelMapperConfig.class
})
class CarImageMetadataQueryCountIntegrationTest {

    private static final int CAR_COUNT = 10;
    private static final long EXPECTED_CAR_PAGE_QUERY_COUNT = 4L;
    private static final long EXPECTED_IMAGE_METADATA_QUERY_COUNT = 1L;

    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("driftify_test")
                    .withUsername("test")
                    .withPassword("test");

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private CarRepository carRepository;

    @Autowired
    private CarImageRepository carImageRepository;

    @Autowired
    private CarResponseMapper carResponseMapper;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.jpa.properties.hibernate.generate_statistics", () -> true);
    }

    @Test
    void shouldLoadCarPagesAndPrimaryImageMetadataWithConstantQueryCount() {
        createCarImageFixture();

        long singleCarPageQueryCount = measureCarPageQueryCount(1);
        long tenCarPageQueryCount = measureCarPageQueryCount(CAR_COUNT);

        assertAll(
                () -> assertEquals(EXPECTED_CAR_PAGE_QUERY_COUNT, singleCarPageQueryCount),
                () -> assertEquals(EXPECTED_CAR_PAGE_QUERY_COUNT, tenCarPageQueryCount)
        );
    }

    @Test
    void shouldLoadAllImageMetadataForCarWithOneQuery() {
        Long carId = createCarImageFixture();

        entityManager.clear();

        Statistics statistics = statistics();
        statistics.clear();

        List<CarImageMetadataProjection> imageMetadata = carImageRepository
                .findImageMetadataByCarId(carId);

        assertAll(
                () -> assertEquals(1, imageMetadata.size()),
                () -> assertEquals(
                        EXPECTED_IMAGE_METADATA_QUERY_COUNT,
                        statistics.getPrepareStatementCount()
                )
        );
    }

    private long measureCarPageQueryCount(int pageSize) {
        entityManager.clear();

        Statistics statistics = statistics();
        statistics.clear();

        Page<Car> cars = carRepository.findByDeletedAtIsNull(PageRequest.of(
                0,
                pageSize,
                Sort.by("id").ascending()
        ));

        Page<CarResponseDTO> responses = carResponseMapper.toResponse(cars);

        assertEquals(pageSize, responses.getContent().size());

        return statistics.getPrepareStatementCount();
    }

    private Long createCarImageFixture() {
        User owner = entityManager.persist(User.builder()
                .username("image_metadata_query_owner")
                .firstName("Image")
                .lastName("Query")
                .password("encoded-password")
                .email("image-metadata-query@driftify.com")
                .isEmailVerified(true)
                .roles(new ArrayList<>())
                .build());

        Long firstCarId = null;

        for (int index = 1; index <= CAR_COUNT; index++) {
            Car car = entityManager.persist(buildCar(owner, index));

            entityManager.persist(CarImage.builder()
                    .car(car)
                    .storageKey("cars/metadata-query-" + index)
                    .url("https://res.cloudinary.com/driftify/image/upload/metadata-query-" + index + ".jpg")
                    .contentType("image/jpeg")
                    .size(1_024L + index)
                    .primaryImage(true)
                    .build());

            if (firstCarId == null) {
                firstCarId = car.getId();
            }
        }

        entityManager.flush();

        return firstCarId;
    }

    private Car buildCar(User owner, int index) {
        return Car.builder()
                .owner(owner)
                .brand("Brand " + index)
                .model("Model " + index)
                .category("Sedan")
                .mileage(10_000 + index)
                .seatingCapacity(5)
                .firstRegistration(LocalDate.of(2020, 1, 1))
                .numberOfDoors(4)
                .fuelType(FuelType.PETROL)
                .transmission(Transmission.AUTOMATIC)
                .fuelConsumption(6.0)
                .dailyRate(new BigDecimal("50.00"))
                .additionalFeatures(Map.of())
                .location(Address.builder()
                        .country("Macedonia")
                        .city("Skopje")
                        .build())
                .build();
    }

    private Statistics statistics() {
        return entityManagerFactory
                .unwrap(SessionFactory.class)
                .getStatistics();
    }
}
