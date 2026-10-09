package com.driftify.service.imple;

import com.driftify.model.CarImage;
import com.driftify.repository.CarImageRepository;
import com.driftify.service.storage.StoredImage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LegacyCarImageBackfillPersistenceServiceTest {

    private static final Long IMAGE_ID = 42L;
    private static final String STORAGE_KEY = "driftify/cars/legacy-image";
    private static final String IMAGE_URL = "https://res.cloudinary.com/test/image/upload/legacy-image.jpg";
    private static final String CONTENT_TYPE = "image/jpeg";
    private static final long IMAGE_SIZE = 1_024L;

    @Mock
    private CarImageRepository carImageRepository;

    private LegacyCarImageBackfillPersistenceService backfillPersistenceService;

    @BeforeEach
    void setUp() {
        backfillPersistenceService = new LegacyCarImageBackfillPersistenceService(
                carImageRepository
        );
    }

    @Test
    void shouldReturnLegacyImageCount() {
        when(carImageRepository.countByDataIsNotNull())
                .thenReturn(3L);

        long legacyImageCount = backfillPersistenceService.countLegacyImages();

        assertEquals(3L, legacyImageCount);

        verify(carImageRepository).countByDataIsNotNull();
    }

    @Test
    void shouldReturnNextLegacyImage() {
        CarImage legacyImage = createLegacyImage();

        when(carImageRepository.findFirstByDataIsNotNullOrderByIdAsc())
                .thenReturn(Optional.of(legacyImage));

        Optional<CarImage> returnedImage = backfillPersistenceService.findNextLegacyImage();

        assertTrue(returnedImage.isPresent());
        assertSame(legacyImage, returnedImage.get());

        verify(carImageRepository).findFirstByDataIsNotNullOrderByIdAsc();
    }

    @Test
    void shouldReplaceLegacyImageDataWithExternalMetadata() {
        StoredImage storedImage = createStoredImage();

        when(carImageRepository.migrateLegacyImageToExternalStorage(
                IMAGE_ID,
                STORAGE_KEY,
                IMAGE_URL,
                CONTENT_TYPE,
                IMAGE_SIZE
        )).thenReturn(1);

        backfillPersistenceService.replaceLegacyImageData(
                IMAGE_ID,
                storedImage
        );

        verify(carImageRepository).migrateLegacyImageToExternalStorage(
                IMAGE_ID,
                STORAGE_KEY,
                IMAGE_URL,
                CONTENT_TYPE,
                IMAGE_SIZE
        );
    }

    @Test
    void shouldRejectLegacyImageReplacementWhenRowWasNotUpdated() {
        StoredImage storedImage = createStoredImage();

        when(carImageRepository.migrateLegacyImageToExternalStorage(
                IMAGE_ID,
                STORAGE_KEY,
                IMAGE_URL,
                CONTENT_TYPE,
                IMAGE_SIZE
        )).thenReturn(0);

        IllegalStateException thrownException = assertThrows(
                IllegalStateException.class,
                () -> backfillPersistenceService.replaceLegacyImageData(
                        IMAGE_ID,
                        storedImage
                )
        );

        assertEquals(
                "Legacy image metadata could not be migrated for image: " + IMAGE_ID,
                thrownException.getMessage()
        );
    }

    private CarImage createLegacyImage() {
        return CarImage.builder()
                .id(IMAGE_ID)
                .data(new byte[]{1, 2, 3})
                .contentType(CONTENT_TYPE)
                .size(3L)
                .build();
    }

    private StoredImage createStoredImage() {
        return new StoredImage(
                STORAGE_KEY,
                IMAGE_URL,
                CONTENT_TYPE,
                IMAGE_SIZE
        );
    }
}
