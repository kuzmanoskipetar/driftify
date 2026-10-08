package com.driftify.service.imple;

import com.driftify.exception.ImageLimitExceededException;
import com.driftify.model.Car;
import com.driftify.model.CarImage;
import com.driftify.repository.CarImageRepository;
import com.driftify.service.CarImageValidationService;
import com.driftify.service.CarValidationService;
import com.driftify.service.storage.StoredImage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CarImageMetadataPersistenceServiceTest {

    private static final Long OWNER_ID = 1L;
    private static final Long CAR_ID = 10L;
    private static final Long IMAGE_ID = 100L;
    private static final Long REPLACEMENT_IMAGE_ID = 101L;
    private static final String FIRST_STORAGE_KEY = "driftify/cars/first-image";
    private static final String SECOND_STORAGE_KEY = "driftify/cars/second-image";
    private static final String FIRST_IMAGE_URL = "https://res.cloudinary.com/test/image/upload/first-image.jpg";
    private static final String SECOND_IMAGE_URL = "https://res.cloudinary.com/test/image/upload/second-image.jpg";

    @Mock
    private CarImageRepository carImageRepository;

    @Mock
    private CarValidationService carValidationService;

    @Mock
    private CarImageValidationService carImageValidationService;

    private CarImageMetadataPersistenceService metadataPersistenceService;

    @BeforeEach
    void setUp() {
        metadataPersistenceService = new CarImageMetadataPersistenceService(
                carImageRepository,
                carValidationService,
                carImageValidationService
        );
    }

    @Test
    void shouldSkipPersistenceWhenNoImagesWereStored() {
        List<CarImage> savedImages = metadataPersistenceService.saveUploadedImages(
                CAR_ID,
                OWNER_ID,
                List.of()
        );

        assertTrue(savedImages.isEmpty());

        verifyNoInteractions(
                carValidationService,
                carImageValidationService,
                carImageRepository
        );
    }

    @Test
    void shouldSaveExternalImageMetadataAndMakeFirstImagePrimary() {
        Car car = createCar();

        StoredImage firstStoredImage = createStoredImage(
                FIRST_STORAGE_KEY,
                FIRST_IMAGE_URL,
                1_000L
        );

        StoredImage secondStoredImage = createStoredImage(
                SECOND_STORAGE_KEY,
                SECOND_IMAGE_URL,
                2_000L
        );

        when(carValidationService.getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(car);

        when(carImageRepository.countByCarId(CAR_ID))
                .thenReturn(0);

        when(carImageRepository.saveAllAndFlush(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        List<CarImage> savedImages = metadataPersistenceService.saveUploadedImages(
                CAR_ID,
                OWNER_ID,
                List.of(firstStoredImage, secondStoredImage)
        );

        ArgumentCaptor<List<CarImage>> imagesCaptor = carImagesCaptor();

        verify(carImageRepository).saveAllAndFlush(imagesCaptor.capture());

        List<CarImage> persistedImages = imagesCaptor.getValue();

        assertAll(
                () -> assertSame(persistedImages, savedImages),
                () -> assertEquals(
                        2,
                        persistedImages.size()
                ),
                () -> assertSame(car, persistedImages.get(0).getCar()),
                () -> assertEquals(
                        FIRST_STORAGE_KEY,
                        persistedImages.get(0).getStorageKey()
                ),
                () -> assertEquals(
                        FIRST_IMAGE_URL,
                        persistedImages.get(0).getUrl()
                ),
                () -> assertEquals(
                        MediaType.IMAGE_JPEG_VALUE,
                        persistedImages.get(0).getContentType()
                ),
                () -> assertEquals(
                        1_000L,
                        persistedImages.get(0).getSize()
                ),
                () -> assertNull(persistedImages.get(0).getData()),
                () -> assertTrue(persistedImages.get(0).isPrimaryImage()),
                () -> assertEquals(
                        SECOND_STORAGE_KEY,
                        persistedImages.get(1).getStorageKey()
                ),
                () -> assertEquals(
                        SECOND_IMAGE_URL,
                        persistedImages.get(1).getUrl()
                ),
                () -> assertNull(persistedImages.get(1).getData()),
                () -> assertFalse(persistedImages.get(1).isPrimaryImage())
        );

        verify(carValidationService).getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID);

        verify(carImageRepository).countByCarId(CAR_ID);
    }

    @Test
    void shouldKeepNewImagesSecondaryWhenCarAlreadyHasImages() {
        Car car = createCar();

        StoredImage storedImage = createStoredImage(
                FIRST_STORAGE_KEY,
                FIRST_IMAGE_URL,
                1_000L
        );

        when(carValidationService.getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(car);

        when(carImageRepository.countByCarId(CAR_ID))
                .thenReturn(3);

        when(carImageRepository.saveAllAndFlush(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        metadataPersistenceService.saveUploadedImages(
                CAR_ID,
                OWNER_ID,
                List.of(storedImage)
        );

        ArgumentCaptor<List<CarImage>> imagesCaptor = carImagesCaptor();

        verify(carImageRepository).saveAllAndFlush(imagesCaptor.capture());

        assertFalse(imagesCaptor.getValue()
                .get(0)
                .isPrimaryImage()
        );
    }

    @Test
    void shouldRejectImagesExceedingMaximumCount() {
        Car car = createCar();

        StoredImage firstStoredImage = createStoredImage(
                FIRST_STORAGE_KEY,
                FIRST_IMAGE_URL,
                1_000L
        );

        StoredImage secondStoredImage = createStoredImage(
                SECOND_STORAGE_KEY,
                SECOND_IMAGE_URL,
                2_000L
        );

        when(carValidationService.getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(car);

        when(carImageRepository.countByCarId(CAR_ID))
                .thenReturn(15);

        ImageLimitExceededException exception = assertThrows(
                ImageLimitExceededException.class,
                () -> metadataPersistenceService.saveUploadedImages(
                        CAR_ID,
                        OWNER_ID,
                        List.of(firstStoredImage, secondStoredImage)
                )
        );

        assertEquals(
                "Maximum number of images per car is 16",
                exception.getMessage()
        );

        verify(carImageRepository, never()).saveAllAndFlush(anyList());
    }

    @Test
    void shouldDeleteSecondaryImageWithoutSelectingReplacement() {
        CarImage image = createCarImage(false);

        when(carImageValidationService.getImageAndVerifyBelongsToCar(CAR_ID, IMAGE_ID))
                .thenReturn(image);

        metadataPersistenceService.deleteImageMetadata(CAR_ID, IMAGE_ID, OWNER_ID);

        verify(carValidationService).getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID);
        verify(carImageValidationService).getImageAndVerifyBelongsToCar(CAR_ID, IMAGE_ID);

        verify(carImageRepository).delete(image);
        verify(carImageRepository, never()).findReplacementImageId(anyLong(), anyLong());
        verify(carImageRepository, never()).flush();
        verify(carImageRepository, never()).promoteImageToPrimary(anyLong(), anyLong());
    }

    @Test
    void shouldPromoteReplacementAfterDeletingPrimaryImage() {
        CarImage primaryImage = createCarImage(true);

        when(carImageValidationService.getImageAndVerifyBelongsToCar(CAR_ID, IMAGE_ID))
                .thenReturn(primaryImage);

        when(carImageRepository.findReplacementImageId(CAR_ID, IMAGE_ID))
                .thenReturn(Optional.of(REPLACEMENT_IMAGE_ID));

        metadataPersistenceService.deleteImageMetadata(CAR_ID, IMAGE_ID, OWNER_ID);

        verify(carValidationService).getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID);

        verify(carImageRepository).delete(primaryImage);
        verify(carImageRepository).flush();
        verify(carImageRepository).promoteImageToPrimary(CAR_ID, REPLACEMENT_IMAGE_ID);
    }

    @Test
    void shouldDeleteLastPrimaryImageWithoutPromotingReplacement() {
        CarImage primaryImage = createCarImage(true);

        when(carImageValidationService.getImageAndVerifyBelongsToCar(CAR_ID, IMAGE_ID))
                .thenReturn(primaryImage);

        when(carImageRepository.findReplacementImageId(CAR_ID, IMAGE_ID))
                .thenReturn(Optional.empty());

        metadataPersistenceService.deleteImageMetadata(CAR_ID, IMAGE_ID, OWNER_ID);

        verify(carImageRepository).delete(primaryImage);
        verify(carImageRepository).flush();
        verify(carImageRepository, never()).promoteImageToPrimary(anyLong(), anyLong());
    }

    @Test
    void shouldStopMetadataDeletionWhenLockedCarValidationFails() {
        RuntimeException validationException = new RuntimeException("Car validation failed");

        when(carValidationService.getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenThrow(validationException);

        RuntimeException thrownException = assertThrows(
                RuntimeException.class,
                () -> metadataPersistenceService.deleteImageMetadata(CAR_ID, IMAGE_ID, OWNER_ID)
        );

        assertSame(validationException, thrownException);

        verifyNoInteractions(
                carImageValidationService,
                carImageRepository
        );
    }

    private Car createCar() {
        return Car.builder()
                .id(CAR_ID)
                .build();
    }

    private CarImage createCarImage(boolean primaryImage) {
        return CarImage.builder()
                .id(IMAGE_ID)
                .car(createCar())
                .primaryImage(primaryImage)
                .build();
    }

    private StoredImage createStoredImage(String storageKey, String url, long size) {
        return new StoredImage(
                storageKey,
                url,
                MediaType.IMAGE_JPEG_VALUE,
                size
        );
    }

    @SuppressWarnings("unchecked")
    private ArgumentCaptor<List<CarImage>> carImagesCaptor() {
        return ArgumentCaptor.forClass(List.class);
    }
}
