package com.driftify.task;

import com.driftify.exception.ImageStorageException;
import com.driftify.model.CarImage;
import com.driftify.service.imple.LegacyCarImageBackfillPersistenceService;
import com.driftify.service.storage.ImageStorageService;
import com.driftify.service.storage.ImageUpload;
import com.driftify.service.storage.StoredImage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.ApplicationArguments;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LegacyCarImageBackfillRunnerTest {

    private static final Long IMAGE_ID = 42L;
    private static final String STORAGE_KEY = "driftify/cars/legacy-image";
    private static final String IMAGE_URL = "https://res.cloudinary.com/test/image/upload/legacy-image.jpg";
    private static final String CONTENT_TYPE = "image/jpeg";

    @Mock
    private LegacyCarImageBackfillPersistenceService backfillPersistenceService;

    @Mock
    private ImageStorageService imageStorageService;

    @Mock
    private ApplicationArguments applicationArguments;

    private LegacyCarImageBackfillRunner backfillRunner;

    @BeforeEach
    void setUp() {
        backfillRunner = new LegacyCarImageBackfillRunner(
                backfillPersistenceService,
                imageStorageService
        );
    }

    @Test
    void shouldCompleteWithoutUploadingWhenNoLegacyImagesExist() {
        when(backfillPersistenceService.countLegacyImages())
                .thenReturn(0L);

        when(backfillPersistenceService.findNextLegacyImage())
                .thenReturn(Optional.empty());

        backfillRunner.run(applicationArguments);

        verify(backfillPersistenceService, times(2)).countLegacyImages();
        verify(backfillPersistenceService).findNextLegacyImage();

        verifyNoInteractions(imageStorageService);
    }

    @Test
    void shouldUploadLegacyImageAndReplaceItsDatabaseData() {
        CarImage legacyImage = createLegacyImage();
        StoredImage storedImage = createStoredImage();

        when(backfillPersistenceService.countLegacyImages())
                .thenReturn(1L, 0L);

        doReturn(Optional.of(legacyImage))
                .doReturn(Optional.empty())
                .when(backfillPersistenceService)
                .findNextLegacyImage();

        when(imageStorageService.upload(any(ImageUpload.class)))
                .thenReturn(storedImage);

        backfillRunner.run(applicationArguments);

        ArgumentCaptor<ImageUpload> uploadCaptor = ArgumentCaptor.forClass(
                ImageUpload.class
        );

        verify(imageStorageService).upload(uploadCaptor.capture());

        ImageUpload capturedUpload = uploadCaptor.getValue();

        assertAll(
                () -> assertArrayEquals(
                        legacyImage.getData(),
                        capturedUpload.data()
                ),
                () -> assertEquals(
                        "legacy-car-image-" + IMAGE_ID,
                        capturedUpload.originalFilename()
                ),
                () -> assertEquals(
                        CONTENT_TYPE,
                        capturedUpload.contentType()
                )
        );

        InOrder migrationOrder = inOrder(
                imageStorageService,
                backfillPersistenceService
        );

        migrationOrder.verify(imageStorageService)
                .upload(any(ImageUpload.class));

        migrationOrder.verify(backfillPersistenceService)
                .replaceLegacyImageData(IMAGE_ID, storedImage);
    }

    @Test
    void shouldStopBackfillWhenExternalUploadFails() {
        CarImage legacyImage = createLegacyImage();

        ImageStorageException storageException = new ImageStorageException(
                "Upload failed"
        );

        when(backfillPersistenceService.countLegacyImages())
                .thenReturn(1L);

        when(backfillPersistenceService.findNextLegacyImage())
                .thenReturn(Optional.of(legacyImage));

        when(imageStorageService.upload(any(ImageUpload.class)))
                .thenThrow(storageException);

        ImageStorageException thrownException = assertThrows(
                ImageStorageException.class,
                () -> backfillRunner.run(applicationArguments)
        );

        assertSame(storageException, thrownException);

        verify(
                backfillPersistenceService,
                never()
        ).replaceLegacyImageData(anyLong(), any(StoredImage.class));

        verify(imageStorageService, never()).delete(anyString());
    }

    @Test
    void shouldDeleteUploadedImageWhenDatabaseReplacementFails() {
        CarImage legacyImage = createLegacyImage();
        StoredImage storedImage = createStoredImage();

        IllegalStateException persistenceException = new IllegalStateException(
                "Database replacement failed"
        );

        when(backfillPersistenceService.countLegacyImages())
                .thenReturn(1L);

        when(backfillPersistenceService.findNextLegacyImage())
                .thenReturn(Optional.of(legacyImage));

        when(imageStorageService.upload(any(ImageUpload.class)))
                .thenReturn(storedImage);

        doThrow(persistenceException)
                .when(backfillPersistenceService)
                .replaceLegacyImageData(IMAGE_ID, storedImage);

        IllegalStateException thrownException = assertThrows(
                IllegalStateException.class,
                () -> backfillRunner.run(applicationArguments)
        );

        assertSame(persistenceException, thrownException);

        verify(imageStorageService).delete(STORAGE_KEY);
    }

    @Test
    void shouldPreserveCleanupFailureAsSuppressedException() {
        CarImage legacyImage = createLegacyImage();
        StoredImage storedImage = createStoredImage();

        IllegalStateException persistenceException = new IllegalStateException(
                "Database replacement failed"
        );

        ImageStorageException cleanupException = new ImageStorageException(
                "Cleanup failed"
        );

        when(backfillPersistenceService.countLegacyImages())
                .thenReturn(1L);

        when(backfillPersistenceService.findNextLegacyImage())
                .thenReturn(Optional.of(legacyImage));

        when(imageStorageService.upload(any(ImageUpload.class)))
                .thenReturn(storedImage);

        doThrow(persistenceException)
                .when(backfillPersistenceService)
                .replaceLegacyImageData(IMAGE_ID, storedImage);

        doThrow(cleanupException)
                .when(imageStorageService)
                .delete(STORAGE_KEY);

        IllegalStateException thrownException = assertThrows(
                IllegalStateException.class,
                () -> backfillRunner.run(applicationArguments)
        );

        assertSame(persistenceException, thrownException);
        assertArrayEquals(
                new Throwable[]{cleanupException},
                thrownException.getSuppressed()
        );
    }

    @Test
    void shouldRejectBackfillWhenLegacyImagesRemain() {
        when(backfillPersistenceService.countLegacyImages())
                .thenReturn(1L);

        when(backfillPersistenceService.findNextLegacyImage())
                .thenReturn(Optional.empty());

        IllegalStateException thrownException = assertThrows(
                IllegalStateException.class,
                () -> backfillRunner.run(applicationArguments)
        );

        assertEquals(
                "Legacy car-image backfill did not complete",
                thrownException.getMessage()
        );

        verify(backfillPersistenceService, times(2)).countLegacyImages();
        verifyNoInteractions(imageStorageService);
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
                3L
        );
    }
}
