package com.driftify.repository;

import com.driftify.model.Car;
import com.driftify.model.CarImage;
import com.driftify.model.User;
import com.driftify.model.embedded.Address;
import com.driftify.model.enumeration.FuelType;
import com.driftify.model.enumeration.Transmission;
import com.driftify.repository.projection.CarImageMetadataProjection;
import com.driftify.repository.projection.CarPrimaryImageProjection;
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
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers
class CarImageRepositoryTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("driftify_test")
                    .withUsername("test")
                    .withPassword("test");

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private CarImageRepository carImageRepository;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void shouldReturnPrimaryImageIdsForSingleCarAndCarCollection() {
        User owner = saveUser("primary_image_owner", "primary-image-owner@driftify.com", "+38970000201");

        Car firstCar = saveCar(owner, "First image car");
        Car secondCar = saveCar(owner, "Second image car");
        Car carWithoutPrimaryImage = saveCar(owner, "Car without primary image");

        CarImage firstCarPrimaryImage = saveImage(firstCar, true, 101);
        saveImage(firstCar, false, 102);

        CarImage secondCarPrimaryImage = saveImage(secondCar, true, 201);

        saveImage(carWithoutPrimaryImage, false, 301);

        Long singlePrimaryImageId = carImageRepository.findPrimaryImageIdByCarId(firstCar.getId()).orElseThrow();

        List<CarPrimaryImageProjection> primaryImageProjections = carImageRepository.findPrimaryImageIdsByCarIds(
                        List.of(
                                firstCar.getId(),
                                secondCar.getId(),
                                carWithoutPrimaryImage.getId()
                        )
                );

        Map<Long, Long> primaryImageIdsByCar = primaryImageProjections.stream()
                        .collect(Collectors.toMap(
                                CarPrimaryImageProjection::getCarId,
                                CarPrimaryImageProjection::getImageId
                        ));

        assertAll(
                () -> assertEquals(firstCarPrimaryImage.getId(), singlePrimaryImageId),
                () -> assertEquals(firstCarPrimaryImage.getId(), primaryImageIdsByCar.get(firstCar.getId())),
                () -> assertEquals(secondCarPrimaryImage.getId(), primaryImageIdsByCar.get(secondCar.getId())),
                () -> assertFalse(primaryImageIdsByCar.containsKey(carWithoutPrimaryImage.getId())),
                () -> assertEquals(2, primaryImageIdsByCar.size())
        );
    }

    @Test
    void shouldDemoteCurrentPrimaryAndPromoteSelectedImage() {
        User owner = saveUser("promotion_owner", "promotion-owner@driftify.com", "+38970000211");
        Car car = saveCar(owner, "Promotion car");

        CarImage originalPrimary = saveImage(car, true, 101);
        CarImage replacementImage = saveImage(car, false, 102);

        carImageRepository.demotePrimaryImageByCarId(car.getId());

        entityManager.clear();

        assertTrue(carImageRepository.findPrimaryImageIdByCarId(car.getId()).isEmpty());

        carImageRepository.promoteImageToPrimary(car.getId(), replacementImage.getId());

        entityManager.clear();

        Long promotedImageId = carImageRepository.findPrimaryImageIdByCarId(car.getId()).orElseThrow();

        assertAll(
                () -> assertEquals(replacementImage.getId(), promotedImageId),
                () -> assertFalse(carImageRepository.findById(
                        originalPrimary.getId())
                                .orElseThrow()
                                .isPrimaryImage()
                ),
                () -> assertTrue(carImageRepository.findById(
                        replacementImage.getId())
                                .orElseThrow()
                                .isPrimaryImage()
                )
        );
    }

    @Test
    void shouldSelectOldestRemainingImageAsReplacement() {
        User owner = saveUser("replacement_owner", "replacement-owner@driftify.com", "+38970000221");
        Car car = saveCar(owner, "Replacement car");

        CarImage currentPrimary = saveImage(car, true, 101);
        CarImage firstReplacement = saveImage(car, false, 102);
        saveImage(car, false, 103);

        Long replacementImageId = carImageRepository.findReplacementImageId(car.getId(), currentPrimary.getId()).orElseThrow();

        assertEquals(firstReplacement.getId(), replacementImageId);
    }

    @Test
    void shouldReturnMetadataWithPrimaryImageFirst() {
        User owner = saveUser("metadata_owner", "metadata-owner@driftify.com", "+38970000231");
        Car car = saveCar(owner, "Metadata car");

        CarImage firstSecondaryImage = saveImage(car, false, 101);
        CarImage primaryImage = saveImage(car, true, 102);
        CarImage secondSecondaryImage = saveImage(car, false, 103);

        List<CarImageMetadataProjection> metadata = carImageRepository.findImageMetadataByCarId(car.getId());

        assertAll(
                () -> assertEquals(3, metadata.size()),
                () -> assertEquals(primaryImage.getId(), metadata.get(0).getId()),
                () -> assertTrue(metadata.get(0).isPrimaryImage()),
                () -> assertEquals(firstSecondaryImage.getId(), metadata.get(1).getId()),
                () -> assertFalse(metadata.get(1).isPrimaryImage()),
                () -> assertEquals(secondSecondaryImage.getId(), metadata.get(2).getId()),
                () -> assertFalse(metadata.get(2).isPrimaryImage()),
                () -> assertEquals("image/jpeg", metadata.get(0).getContentType()),
                () -> assertEquals(102L, metadata.get(0).getSize()),
                () -> assertNotNull(metadata.get(0).getCreatedAt())
        );
    }

    @Test
    void shouldRejectSecondPrimaryImageForSameCar() {
        User owner = saveUser("unique_primary_owner", "unique-primary-owner@driftify.com", "+38970000241");
        Car car = saveCar(owner, "Unique primary car");

        saveImage(car, true, 101);

        CarImage duplicatePrimaryImage = buildImage(car, true, 102);

        assertThrows(
                DataIntegrityViolationException.class,
                () -> carImageRepository.saveAndFlush(duplicatePrimaryImage)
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

    private CarImage saveImage(Car car, boolean primaryImage, long size) {
        return entityManager.persistAndFlush(buildImage(car, primaryImage, size));
    }

    private CarImage buildImage(Car car, boolean primaryImage, long size) {
        return CarImage.builder()
                .car(car)
                .data(new byte[]{1, 2, 3})
                .contentType("image/jpeg")
                .size(size)
                .primaryImage(primaryImage)
                .build();
    }
}