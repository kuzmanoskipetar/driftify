package com.driftify.car.image.storage.cloudinary;

import com.cloudinary.Cloudinary;
import com.cloudinary.Uploader;
import com.driftify.car.image.storage.exception.ImageStorageException;
import com.driftify.car.image.storage.ImageUpload;
import com.driftify.car.image.storage.StoredImage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CloudinaryImageStorageServiceTest {

    private static final String STORAGE_KEY = "driftify-image-key";
    private static final String IMAGE_URL = "https://res.cloudinary.com/test/image/upload/driftify-image-key.jpg";
    private static final String ORIGINAL_FILENAME = "car.jpg";
    private static final String CONTENT_TYPE = "image/jpeg";
    private static final byte[] IMAGE_DATA = {1, 2, 3};

    @Mock
    private Cloudinary cloudinary;

    @Mock
    private Uploader uploader;

    private CloudinaryImageStorageService imageStorageService;

    @BeforeEach
    void setUp() {
        when(cloudinary.uploader())
                .thenReturn(uploader);

        imageStorageService = new CloudinaryImageStorageService(cloudinary);
    }

    @Test
    void shouldUploadImageAndMapProviderResponse() throws IOException {
        Map<String, Object> uploadResult = Map.of(
                "public_id", STORAGE_KEY,
                "secure_url", IMAGE_URL,
                "bytes", 3
        );

        when(uploader.upload(same(IMAGE_DATA), anyMap()))
                .thenReturn(uploadResult);

        StoredImage storedImage = imageStorageService.upload(createImageUpload());

        ArgumentCaptor<Map<String, Object>> optionsCaptor = optionsCaptor();

        verify(uploader).upload(
                same(IMAGE_DATA),
                optionsCaptor.capture()
        );

        Map<String, Object> uploadOptions = optionsCaptor.getValue();

        assertAll(
                () -> assertEquals(
                        STORAGE_KEY,
                        storedImage.storageKey()
                ),
                () -> assertEquals(
                        IMAGE_URL,
                        storedImage.url()
                ),
                () -> assertEquals(
                        CONTENT_TYPE,
                        storedImage.contentType()
                ),
                () -> assertEquals(
                        3L,
                        storedImage.size()
                ),
                () -> assertEquals(
                        "image",
                        uploadOptions.get("resource_type")
                ),
                () -> assertEquals(
                        "driftify/cars",
                        uploadOptions.get("asset_folder")
                ),
                () -> assertEquals(
                        ORIGINAL_FILENAME,
                        uploadOptions.get("filename_override")
                ),
                () -> assertEquals(
                        false,
                        uploadOptions.get("overwrite")
                )
        );
    }

    @Test
    void shouldTranslateUploadFailure() throws IOException {
        IOException storageFailure = new IOException("Cloudinary unavailable");

        when(uploader.upload(same(IMAGE_DATA), anyMap()))
                .thenThrow(storageFailure);

        ImageStorageException exception = assertThrows(
                ImageStorageException.class,
                () -> imageStorageService.upload(createImageUpload())
        );

        assertAll(
                () -> assertEquals(
                        "Failed to upload image to external storage",
                        exception.getMessage()
                ),
                () -> assertSame(
                        storageFailure,
                        exception.getCause()
                )
        );
    }

    @Test
    void shouldRejectUploadResponseMissingRequiredStringField() throws IOException {
        Map<String, Object> uploadResult = Map.of(
                "public_id", STORAGE_KEY,
                "bytes", 3
        );

        when(uploader.upload(same(IMAGE_DATA), anyMap()))
                .thenReturn(uploadResult);

        ImageStorageException exception = assertThrows(
                ImageStorageException.class,
                () -> imageStorageService.upload(createImageUpload())
        );

        assertEquals(
                "External storage response is missing field: secure_url",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectUploadResponseWithInvalidSize() throws IOException {
        Map<String, Object> uploadResult = Map.of(
                "public_id", STORAGE_KEY,
                "secure_url", IMAGE_URL,
                "bytes", "3"
        );

        when(uploader.upload(same(IMAGE_DATA), anyMap()))
                .thenReturn(uploadResult);

        ImageStorageException exception = assertThrows(
                ImageStorageException.class,
                () -> imageStorageService.upload(createImageUpload())
        );

        assertEquals(
                "External storage response is missing field: bytes",
                exception.getMessage()
        );
    }

    @Test
    void shouldDeleteImageAndInvalidateCachedCopies() throws IOException {
        when(uploader.destroy(eq(STORAGE_KEY), anyMap()))
                .thenReturn(Map.of("result", "ok"));

        imageStorageService.delete(STORAGE_KEY);

        ArgumentCaptor<Map<String, Object>> optionsCaptor = optionsCaptor();

        verify(uploader).destroy(
                eq(STORAGE_KEY),
                optionsCaptor.capture()
        );

        Map<String, Object> deletionOptions = optionsCaptor.getValue();

        assertAll(
                () -> assertEquals(
                        "image",
                        deletionOptions.get("resource_type")
                ),
                () -> assertEquals(
                        true,
                        deletionOptions.get("invalidate")
                )
        );
    }

    @Test
    void shouldTreatAlreadyMissingImageAsSuccessfullyDeleted() throws IOException {
        when(uploader.destroy(eq(STORAGE_KEY), anyMap()))
                .thenReturn(Map.of("result", "not found"));

        assertDoesNotThrow(
                () -> imageStorageService.delete(STORAGE_KEY)
        );
    }

    @Test
    void shouldRejectUnexpectedDeletionResult() throws IOException {
        when(uploader.destroy(eq(STORAGE_KEY), anyMap()))
                .thenReturn(Map.of("result", "failed"));

        ImageStorageException exception = assertThrows(
                ImageStorageException.class,
                () -> imageStorageService.delete(STORAGE_KEY)
        );

        assertEquals(
                "External storage returned an unexpected deletion result",
                exception.getMessage()
        );
    }

    @Test
    void shouldTranslateDeletionFailure() throws IOException {
        IOException storageFailure = new IOException("Cloudinary unavailable");

        when(uploader.destroy(eq(STORAGE_KEY), anyMap()))
                .thenThrow(storageFailure);

        ImageStorageException exception = assertThrows(
                ImageStorageException.class,
                () -> imageStorageService.delete(STORAGE_KEY)
        );

        assertAll(
                () -> assertEquals(
                        "Failed to delete image from external storage",
                        exception.getMessage()
                ),
                () -> assertSame(
                        storageFailure,
                        exception.getCause()
                )
        );
    }

    private ImageUpload createImageUpload() {
        return new ImageUpload(
                IMAGE_DATA,
                ORIGINAL_FILENAME,
                CONTENT_TYPE
        );
    }

    @SuppressWarnings("unchecked")
    private ArgumentCaptor<Map<String, Object>> optionsCaptor() {
        return ArgumentCaptor.forClass(Map.class);
    }
}
