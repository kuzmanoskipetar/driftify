package com.driftify.car.image.repository;

import com.driftify.car.listing.model.Car;
import com.driftify.car.image.model.CarImage;
import com.driftify.user.model.User;
import com.driftify.car.listing.model.embedded.Address;
import com.driftify.car.listing.model.enumeration.FuelType;
import com.driftify.car.listing.model.enumeration.Transmission;
import com.driftify.car.image.repository.projection.CarImageMetadataProjection;
import com.driftify.car.image.repository.projection.CarPrimaryImageProjection;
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
    void shouldReturnPrimaryImageMetadataForSingleCarAndCarCollection() {
        User owner = saveUser("primary_image_owner", "primary-image-owner@driftify.com", "+38970000201");

        Car firstCar = saveCar(owner, "First image car");
        Car secondCar = saveCar(owner, "Second image car");
        Car carWithoutPrimaryImage = saveCar(owner, "Car without primary image");

        CarImage firstCarPrimaryImage = saveExternalImage(
                firstCar,
                true,
                101,
                "first-primary-key",
                "https://res.cloudinary.com/test/image/upload/first.jpg"
        );

        saveImage(firstCar, false, 102);

        CarImage secondCarPrimaryImage = saveExternalImage(
                secondCar,
                true,
                201,
                "second-primary-key",
                "https://res.cloudinary.com/test/image/upload/second.jpg"
        );

        saveImage(carWithoutPrimaryImage, false, 301);

        CarPrimaryImageProjection singlePrimaryImage = carImageRepository
                .findPrimaryImageByCarId(firstCar.getId())
                .orElseThrow();

        List<CarPrimaryImageProjection> primaryImageProjections = carImageRepository
                .findPrimaryImagesByCarIds(
                        List.of(
                                firstCar.getId(),
                                secondCar.getId(),
                                carWithoutPrimaryImage.getId()
                        )
                );

        Map<Long, CarPrimaryImageProjection> primaryImagesByCar = primaryImageProjections.stream()
                .collect(Collectors.toMap(
                        CarPrimaryImageProjection::getCarId,
                        primaryImage -> primaryImage
                ));

        assertAll(
                () -> assertEquals(
                        firstCarPrimaryImage.getId(),
                        singlePrimaryImage.getImageId()
                ),
                () -> assertEquals(
                        firstCarPrimaryImage.getUrl(),
                        singlePrimaryImage.getImageUrl()
                ),
                () -> assertEquals(
                        firstCarPrimaryImage.getId(),
                        primaryImagesByCar
                                .get(firstCar.getId())
                                .getImageId()
                ),
                () -> assertEquals(
                        firstCarPrimaryImage.getUrl(),
                        primaryImagesByCar
                                .get(firstCar.getId())
                                .getImageUrl()
                ),
                () -> assertEquals(
                        secondCarPrimaryImage.getId(),
                        primaryImagesByCar
                                .get(secondCar.getId())
                                .getImageId()
                ),
                () -> assertEquals(
                        secondCarPrimaryImage.getUrl(),
                        primaryImagesByCar
                                .get(secondCar.getId())
                                .getImageUrl()
                ),
                () -> assertFalse(
                        primaryImagesByCar.containsKey(
                                carWithoutPrimaryImage.getId()
                        )
                ),
                () -> assertEquals(2, primaryImagesByCar.size())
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

        assertTrue(
                carImageRepository
                        .findPrimaryImageByCarId(car.getId())
                        .isEmpty()
        );

        carImageRepository.promoteImageToPrimary(car.getId(), replacementImage.getId());

        entityManager.clear();

        Long promotedImageId = carImageRepository
                .findPrimaryImageByCarId(car.getId())
                .orElseThrow()
                .getImageId();

        assertAll(
                () -> assertEquals(replacementImage.getId(), promotedImageId),
                () -> assertFalse(carImageRepository.findById(originalPrimary.getId())
                        .orElseThrow()
                        .isPrimaryImage()),
                () -> assertTrue(carImageRepository.findById(replacementImage.getId())
                        .orElseThrow()
                        .isPrimaryImage())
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
        CarImage primaryImage = saveExternalImage(
                car,
                true,
                102,
                "metadata-primary-key",
                "https://res.cloudinary.com/test/image/upload/metadata.jpg"
        );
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
                () -> assertEquals(primaryImage.getUrl(), metadata.get(0).getUrl()),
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

    private CarImage saveExternalImage(
            Car car,
            boolean primaryImage,
            long size,
            String storageKey,
            String url
    ) {
        CarImage image = CarImage.builder()
                .car(car)
                .storageKey(storageKey)
                .url(url)
                .contentType("image/jpeg")
                .size(size)
                .primaryImage(primaryImage)
                .build();

        return entityManager.persistAndFlush(image);
    }

    private CarImage buildImage(Car car, boolean primaryImage, long size) {
        return CarImage.builder()
                .car(car)
                .storageKey("test-image-" + size)
                .url("https://res.cloudinary.com/test/image/upload/test-image-" + size + ".jpg")
                .contentType("image/jpeg")
                .size(size)
                .primaryImage(primaryImage)
                .build();
    }
}
