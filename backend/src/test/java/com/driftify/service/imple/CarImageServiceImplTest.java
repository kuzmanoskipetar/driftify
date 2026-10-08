package com.driftify.service.imple;

import com.driftify.exception.ImageLimitExceededException;
import com.driftify.exception.ImageStorageException;
import com.driftify.exception.InvalidImageException;
import com.driftify.model.Car;
import com.driftify.model.CarImage;
import com.driftify.model.dto.CarImageResponseDTO;
import com.driftify.model.dto.CarImageUploadResponseDTO;
import com.driftify.repository.CarImageRepository;
import com.driftify.repository.projection.CarImageMetadataProjection;
import com.driftify.service.CarImageValidationService;
import com.driftify.service.CarValidationService;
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
import org.modelmapper.ModelMapper;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CarImageServiceImplTest {

    private static final Long OWNER_ID = 1L;
    private static final Long CAR_ID = 10L;
    private static final Long IMAGE_ID = 100L;
    private static final String IMAGE_URL = "https://res.cloudinary.com/test/image/upload/car-image.jpg";
    private static final String FIRST_STORAGE_KEY = "driftify/cars/first-image";
    private static final String SECOND_STORAGE_KEY = "driftify/cars/second-image";
    private static final String SECOND_IMAGE_URL = "https://res.cloudinary.com/test/image/upload/second-image.jpg";

    @Mock
    private CarImageRepository carImageRepository;

    @Mock
    private CarValidationService carValidationService;

    @Mock
    private CarImageValidationService carImageValidationService;

    @Mock
    private CarImageMetadataPersistenceService metadataPersistenceService;

    @Mock
    private ImageStorageService imageStorageService;

    @Mock
    private ModelMapper modelMapper;

    private CarImageServiceImpl carImageService;

    @BeforeEach
    void setUp() {
        carImageService = new CarImageServiceImpl(
                carImageRepository,
                carValidationService,
                carImageValidationService,
                metadataPersistenceService,
                imageStorageService,
                modelMapper
        );
    }

    @Test
    void shouldUploadValidImagesAndPersistExternalMetadata() {
        Car car = createCar();

        MockMultipartFile firstImage = createImage(
                "front.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                new byte[]{1, 2, 3}
        );

        MockMultipartFile secondImage = createImage(
                "side.png",
                MediaType.IMAGE_PNG_VALUE,
                new byte[]{4, 5}
        );

        StoredImage firstStoredImage = createStoredImage(
                FIRST_STORAGE_KEY,
                IMAGE_URL,
                MediaType.IMAGE_JPEG_VALUE,
                3L
        );

        StoredImage secondStoredImage = createStoredImage(
                SECOND_STORAGE_KEY,
                SECOND_IMAGE_URL,
                MediaType.IMAGE_PNG_VALUE,
                2L
        );

        List<CarImage> savedImages = List.of(
                createExternalCarImage(IMAGE_ID, firstStoredImage, true),
                createExternalCarImage(IMAGE_ID + 1, secondStoredImage, false)
        );

        when(carValidationService.getActiveCarAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(car);

        when(carImageRepository.countByCarId(CAR_ID))
                .thenReturn(0);

        when(imageStorageService.upload(any(ImageUpload.class)))
                .thenReturn(firstStoredImage, secondStoredImage);

        when(metadataPersistenceService.saveUploadedImages(eq(CAR_ID), eq(OWNER_ID), anyList()))
                .thenReturn(savedImages);

        when(modelMapper.map(any(CarImage.class), eq(CarImageResponseDTO.class)))
                .thenAnswer(invocation -> {
                    CarImage image = invocation.getArgument(0);

                    return CarImageResponseDTO.builder()
                            .id(image.getId())
                            .url(image.getUrl())
                            .contentType(image.getContentType())
                            .size(image.getSize())
                            .primaryImage(image.isPrimaryImage())
                            .build();
                });

        CarImageUploadResponseDTO response = carImageService.uploadImages(
                CAR_ID,
                OWNER_ID,
                List.of(firstImage, secondImage)
        );

        ArgumentCaptor<ImageUpload> imageUploadCaptor = ArgumentCaptor.forClass(ImageUpload.class);

        verify(imageStorageService, times(2)).upload(imageUploadCaptor.capture());

        ArgumentCaptor<List<StoredImage>> storedImagesCaptor = storedImagesCaptor();

        verify(metadataPersistenceService).saveUploadedImages(eq(CAR_ID), eq(OWNER_ID), storedImagesCaptor.capture());

        List<ImageUpload> uploadedImages = imageUploadCaptor.getAllValues();
        List<StoredImage> persistedMetadata = storedImagesCaptor.getValue();

        assertAll(
                () -> assertEquals(
                        2,
                        uploadedImages.size()
                ),
                () -> assertArrayEquals(
                        new byte[]{1, 2, 3},
                        uploadedImages.get(0).data()
                ),
                () -> assertEquals(
                        "front.jpg",
                        uploadedImages.get(0).originalFilename()
                ),
                () -> assertEquals(
                        MediaType.IMAGE_JPEG_VALUE,
                        uploadedImages.get(0).contentType()
                ),
                () -> assertArrayEquals(
                        new byte[]{4, 5},
                        uploadedImages.get(1).data()
                ),
                () -> assertEquals(
                        "side.png",
                        uploadedImages.get(1).originalFilename()
                ),
                () -> assertEquals(
                        List.of(firstStoredImage, secondStoredImage),
                        persistedMetadata
                ),
                () -> assertEquals(
                        2,
                        response.getImages().size()
                ),
                () -> assertEquals(
                        IMAGE_URL,
                        response.getImages().get(0).getUrl()
                ),
                () -> assertEquals(
                        SECOND_IMAGE_URL,
                        response.getImages().get(1).getUrl()
                ),
                () -> assertEquals(
                        "All images uploaded successfully",
                        response.getMessage()
                )
        );

        verify(carValidationService).getActiveCarAndVerifyOwner(CAR_ID, OWNER_ID);
        verify(carValidationService, never()).getActiveCarForUpdateAndVerifyOwner(anyLong(), anyLong());
    }

    @Test
    void shouldUploadValidImagesAndReportInvalidFiles() {
        Car car = createCar();

        MockMultipartFile validImage = createImage(
                "valid.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                new byte[]{1, 2, 3}
        );

        MockMultipartFile invalidFile = createImage(
                "document.txt",
                MediaType.TEXT_PLAIN_VALUE,
                new byte[]{4, 5}
        );

        StoredImage storedImage = createStoredImage(
                FIRST_STORAGE_KEY,
                IMAGE_URL,
                MediaType.IMAGE_JPEG_VALUE,
                3L
        );

        CarImage savedImage = createExternalCarImage(
                IMAGE_ID,
                storedImage,
                true
        );

        when(carValidationService.getActiveCarAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(car);

        when(carImageRepository.countByCarId(CAR_ID))
                .thenReturn(0);

        when(imageStorageService.upload(any(ImageUpload.class)))
                .thenReturn(storedImage);

        when(metadataPersistenceService.saveUploadedImages(CAR_ID, OWNER_ID, List.of(storedImage)))
                .thenReturn(List.of(savedImage));

        when(modelMapper.map(savedImage, CarImageResponseDTO.class))
                .thenReturn(
                        CarImageResponseDTO.builder()
                                .id(IMAGE_ID)
                                .url(IMAGE_URL)
                                .build()
                );

        CarImageUploadResponseDTO response = carImageService.uploadImages(
                CAR_ID,
                OWNER_ID,
                List.of(validImage, invalidFile)
        );

        assertAll(
                () -> assertEquals(
                        1,
                        response.getImages().size()
                ),
                () -> assertEquals(
                        IMAGE_URL,
                        response.getImages().get(0).getUrl()
                ),
                () -> assertTrue(response.getMessage().contains("File must be an image: document.txt"))
        );

        verify(imageStorageService, times(1)).upload(any(ImageUpload.class));

        verify(metadataPersistenceService).saveUploadedImages(CAR_ID, OWNER_ID, List.of(storedImage));
    }

    @Test
    void shouldSkipStorageAndPersistenceWhenEveryImageIsInvalid() {
        MockMultipartFile invalidFile = createImage(
                "document.txt",
                MediaType.TEXT_PLAIN_VALUE,
                new byte[]{1, 2, 3}
        );

        when(carValidationService.getActiveCarAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(createCar());

        when(carImageRepository.countByCarId(CAR_ID))
                .thenReturn(0);

        CarImageUploadResponseDTO response = carImageService.uploadImages(
                CAR_ID,
                OWNER_ID,
                List.of(invalidFile)
        );

        assertAll(
                () -> assertTrue(response.getImages().isEmpty()),
                () -> assertTrue(response.getMessage().contains("File must be an image: document.txt"))
        );

        verifyNoInteractions(
                imageStorageService,
                metadataPersistenceService,
                modelMapper
        );
    }

    @Test
    void shouldReportImageProcessingFailureWhenFileCannotBeRead() throws IOException {
        MultipartFile unreadableImage = mock(MultipartFile.class);

        when(carValidationService.getActiveCarAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(createCar());

        when(carImageRepository.countByCarId(CAR_ID))
                .thenReturn(0);

        when(unreadableImage.isEmpty())
                .thenReturn(false);

        when(unreadableImage.getSize())
                .thenReturn(3L);

        when(unreadableImage.getContentType())
                .thenReturn(MediaType.IMAGE_JPEG_VALUE);

        when(unreadableImage.getOriginalFilename())
                .thenReturn("broken.jpg");

        when(unreadableImage.getBytes())
                .thenThrow(new IOException("Unable to read image"));

        CarImageUploadResponseDTO response = carImageService.uploadImages(
                CAR_ID,
                OWNER_ID,
                List.of(unreadableImage)
        );

        assertAll(
                () -> assertTrue(response.getImages().isEmpty()),
                () -> assertTrue(response.getMessage().contains("Failed to process image: broken.jpg"))
        );

        verifyNoInteractions(
                imageStorageService,
                metadataPersistenceService,
                modelMapper
        );
    }

    @Test
    void shouldRejectEmptyUploadRequest() {
        InvalidImageException exception = assertThrows(
                InvalidImageException.class,
                () -> carImageService.uploadImages(CAR_ID, OWNER_ID, List.of())
        );

        assertEquals(
                "At least one image file is required",
                exception.getMessage()
        );

        verifyNoInteractions(
                carValidationService,
                carImageValidationService,
                carImageRepository,
                imageStorageService,
                metadataPersistenceService,
                modelMapper
        );
    }

    @Test
    void shouldRejectUploadExceedingMaximumImageCountBeforeExternalStorage() {
        MockMultipartFile image = createImage(
                "extra.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                new byte[]{1, 2, 3}
        );

        when(carValidationService.getActiveCarAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(createCar());

        when(carImageRepository.countByCarId(CAR_ID))
                .thenReturn(16);

        ImageLimitExceededException exception = assertThrows(
                ImageLimitExceededException.class,
                () -> carImageService.uploadImages(CAR_ID, OWNER_ID, List.of(image))
        );

        assertEquals(
                "Maximum number of images per car is 16",
                exception.getMessage()
        );

        verifyNoInteractions(
                imageStorageService,
                metadataPersistenceService,
                modelMapper
        );
    }

    @Test
    void shouldPersistSuccessfulImagesAndReportStorageFailures() {
        MockMultipartFile firstImage = createImage(
                "failed.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                new byte[]{1, 2, 3}
        );

        MockMultipartFile secondImage = createImage(
                "successful.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                new byte[]{4, 5, 6}
        );

        StoredImage storedImage = createStoredImage(
                FIRST_STORAGE_KEY,
                IMAGE_URL,
                MediaType.IMAGE_JPEG_VALUE,
                3L
        );

        CarImage savedImage = createExternalCarImage(
                IMAGE_ID,
                storedImage,
                true
        );

        when(carValidationService.getActiveCarAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(createCar());

        when(carImageRepository.countByCarId(CAR_ID))
                .thenReturn(0);

        when(imageStorageService.upload(any(ImageUpload.class)))
                .thenThrow(new ImageStorageException("Storage unavailable"))
                .thenReturn(storedImage);

        when(metadataPersistenceService.saveUploadedImages(CAR_ID, OWNER_ID, List.of(storedImage)))
                .thenReturn(List.of(savedImage));

        when(modelMapper.map(savedImage, CarImageResponseDTO.class))
                .thenReturn(
                        CarImageResponseDTO.builder()
                                .id(IMAGE_ID)
                                .url(IMAGE_URL)
                                .build()
                );

        CarImageUploadResponseDTO response = carImageService.uploadImages(
                CAR_ID,
                OWNER_ID,
                List.of(firstImage, secondImage)
        );

        assertAll(
                () -> assertEquals(
                        1,
                        response.getImages().size()
                ),
                () -> assertTrue(response.getMessage().contains("Failed to store image: failed.jpg"))
        );

        verify(imageStorageService, times(2)).upload(any(ImageUpload.class));

        verify(metadataPersistenceService).saveUploadedImages(CAR_ID, OWNER_ID, List.of(storedImage));
    }

    @Test
    void shouldSkipMetadataPersistenceWhenEveryStorageUploadFails() {
        MockMultipartFile image = createImage(
                "failed.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                new byte[]{1, 2, 3}
        );

        when(carValidationService.getActiveCarAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(createCar());

        when(carImageRepository.countByCarId(CAR_ID))
                .thenReturn(0);

        when(imageStorageService.upload(any(ImageUpload.class)))
                .thenThrow(new ImageStorageException("Storage unavailable"));

        CarImageUploadResponseDTO response = carImageService.uploadImages(CAR_ID, OWNER_ID, List.of(image));

        assertAll(
                () -> assertTrue(response.getImages().isEmpty()),
                () -> assertTrue(response.getMessage().contains("Failed to store image: failed.jpg"))
        );

        verifyNoInteractions(metadataPersistenceService, modelMapper);
    }

    @Test
    void shouldDeleteStoredImagesWhenMetadataPersistenceFails() {
        MockMultipartFile firstImage = createImage(
                "front.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                new byte[]{1, 2, 3}
        );

        MockMultipartFile secondImage = createImage(
                "side.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                new byte[]{4, 5, 6}
        );

        StoredImage firstStoredImage = createStoredImage(
                FIRST_STORAGE_KEY,
                IMAGE_URL,
                MediaType.IMAGE_JPEG_VALUE,
                3L
        );

        StoredImage secondStoredImage = createStoredImage(
                SECOND_STORAGE_KEY,
                SECOND_IMAGE_URL,
                MediaType.IMAGE_JPEG_VALUE,
                3L
        );

        RuntimeException persistenceException = new RuntimeException("Database persistence failed");

        when(carValidationService.getActiveCarAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(createCar());

        when(carImageRepository.countByCarId(CAR_ID))
                .thenReturn(0);

        when(imageStorageService.upload(any(ImageUpload.class)))
                .thenReturn(firstStoredImage, secondStoredImage);

        when(metadataPersistenceService.saveUploadedImages(
                CAR_ID,
                OWNER_ID,
                List.of(firstStoredImage, secondStoredImage))
        ).thenThrow(persistenceException);

        RuntimeException thrownException = assertThrows(
                RuntimeException.class,
                () -> carImageService.uploadImages(
                        CAR_ID,
                        OWNER_ID,
                        List.of(firstImage, secondImage)
                )
        );

        assertSame(persistenceException, thrownException);

        verify(imageStorageService).delete(FIRST_STORAGE_KEY);
        verify(imageStorageService).delete(SECOND_STORAGE_KEY);

        verifyNoInteractions(modelMapper);
    }

    @Test
    void shouldPreservePersistenceFailureWhenStorageCleanupAlsoFails() {
        MockMultipartFile image = createImage(
                "front.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                new byte[]{1, 2, 3}
        );

        StoredImage storedImage = createStoredImage(
                FIRST_STORAGE_KEY,
                IMAGE_URL,
                MediaType.IMAGE_JPEG_VALUE,
                3L
        );

        RuntimeException persistenceException = new RuntimeException("Database persistence failed");
        ImageStorageException cleanupException = new ImageStorageException("Storage cleanup failed");

        when(carValidationService.getActiveCarAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(createCar());

        when(carImageRepository.countByCarId(CAR_ID))
                .thenReturn(0);

        when(imageStorageService.upload(any(ImageUpload.class)))
                .thenReturn(storedImage);

        when(metadataPersistenceService.saveUploadedImages(
                CAR_ID,
                OWNER_ID,
                List.of(storedImage)
        )).thenThrow(persistenceException);

        doThrow(cleanupException)
                .when(imageStorageService)
                .delete(FIRST_STORAGE_KEY);

        RuntimeException thrownException = assertThrows(
                RuntimeException.class,
                () -> carImageService.uploadImages(
                        CAR_ID,
                        OWNER_ID,
                        List.of(image)
                )
        );

        assertAll(
                () -> assertSame(
                        persistenceException,
                        thrownException
                ),
                () -> assertArrayEquals(
                        new Throwable[]{cleanupException},
                        thrownException.getSuppressed()
                )
        );
    }

    @Test
    void shouldReturnImageWhenItBelongsToRequestedCar() {
        CarImage image = createCarImage(IMAGE_ID, true);

        when(carImageValidationService.getImageAndVerifyBelongsToCar(CAR_ID, IMAGE_ID))
                .thenReturn(image);

        CarImage result = carImageService.getImage(CAR_ID, IMAGE_ID);

        assertSame(image, result);

        verify(carValidationService).getCarOrThrow(CAR_ID);
        verify(carImageValidationService).getImageAndVerifyBelongsToCar(CAR_ID, IMAGE_ID);
    }

    @Test
    void shouldReturnCarImageMetadata() {
        LocalDateTime createdAt = LocalDateTime.of(
                2026,
                6,
                20,
                12,
                30
        );

        CarImageMetadataProjection metadata = mock(CarImageMetadataProjection.class);

        when(metadata.getId())
                .thenReturn(IMAGE_ID);

        when(metadata.getUrl())
                .thenReturn(IMAGE_URL);

        when(metadata.getContentType())
                .thenReturn(MediaType.IMAGE_JPEG_VALUE);

        when(metadata.getSize())
                .thenReturn(3L);

        when(metadata.isPrimaryImage())
                .thenReturn(true);

        when(metadata.getCreatedAt())
                .thenReturn(createdAt);

        when(carImageRepository.findImageMetadataByCarId(CAR_ID))
                .thenReturn(List.of(metadata));

        List<CarImageResponseDTO> response = carImageService.getCarImages(CAR_ID);

        assertAll(
                () -> assertEquals(
                        1,
                        response.size()
                ),
                () -> assertEquals(
                        IMAGE_ID,
                        response.get(0).getId()
                ),
                () -> assertEquals(
                        IMAGE_URL,
                        response.get(0).getUrl()
                ),
                () -> assertEquals(
                        MediaType.IMAGE_JPEG_VALUE,
                        response.get(0).getContentType()
                ),
                () -> assertEquals(
                        3L,
                        response.get(0).getSize()
                ),
                () -> assertTrue(response.get(0).isPrimaryImage()),
                () -> assertEquals(
                        createdAt,
                        response.get(0).getCreatedAt()
                )
        );

        verify(carValidationService).getCarOrThrow(CAR_ID);
    }

    @Test
    void shouldReplaceCurrentPrimaryImage() {
        CarImage image = createCarImage(IMAGE_ID, false);

        when(carImageValidationService.getImageAndVerifyBelongsToCar(CAR_ID, IMAGE_ID))
                .thenReturn(image);

        carImageService.setPrimaryImage(CAR_ID, IMAGE_ID, OWNER_ID);

        assertTrue(image.isPrimaryImage());

        verify(carValidationService).getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID);

        verify(carImageRepository).demotePrimaryImageByCarId(CAR_ID);
        verify(carImageRepository).save(image);
    }

    @Test
    void shouldDoNothingWhenSelectedImageIsAlreadyPrimary() {
        CarImage image = createCarImage(IMAGE_ID, true);

        when(carImageValidationService.getImageAndVerifyBelongsToCar(CAR_ID, IMAGE_ID))
                .thenReturn(image);

        carImageService.setPrimaryImage(CAR_ID, IMAGE_ID, OWNER_ID);

        verify(carImageRepository, never()).demotePrimaryImageByCarId(anyLong());
        verify(carImageRepository, never()).save(any(CarImage.class));
    }

    @Test
    void shouldDeleteExternalImageBeforeDeletingMetadata() {
        CarImage image = createExternalCarImage(
                IMAGE_ID,
                createStoredImage(FIRST_STORAGE_KEY, IMAGE_URL, MediaType.IMAGE_JPEG_VALUE, 3L),
                true
        );

        when(carImageValidationService.getImageAndVerifyBelongsToCar(CAR_ID, IMAGE_ID))
                .thenReturn(image);

        carImageService.deleteImage(CAR_ID, IMAGE_ID, OWNER_ID);

        InOrder deletionOrder = inOrder(imageStorageService, metadataPersistenceService);

        deletionOrder.verify(imageStorageService).delete(FIRST_STORAGE_KEY);
        deletionOrder.verify(metadataPersistenceService).deleteImageMetadata(CAR_ID, IMAGE_ID, OWNER_ID);

        verify(carValidationService).getActiveCarAndVerifyOwner(CAR_ID, OWNER_ID);
        verify(carValidationService, never()).getActiveCarForUpdateAndVerifyOwner(anyLong(), anyLong());
    }

    @Test
    void shouldSkipExternalStorageWhenDeletingLegacyImage() {
        CarImage legacyImage = createCarImage(IMAGE_ID, false);

        when(carImageValidationService.getImageAndVerifyBelongsToCar(CAR_ID, IMAGE_ID))
                .thenReturn(legacyImage);

        carImageService.deleteImage(CAR_ID, IMAGE_ID, OWNER_ID);

        verifyNoInteractions(imageStorageService);

        verify(metadataPersistenceService).deleteImageMetadata(CAR_ID, IMAGE_ID, OWNER_ID);
    }

    @Test
    void shouldKeepMetadataWhenExternalImageDeletionFails() {
        CarImage image = createExternalCarImage(
                IMAGE_ID,
                createStoredImage(FIRST_STORAGE_KEY, IMAGE_URL, MediaType.IMAGE_JPEG_VALUE, 3L),
                true
        );

        ImageStorageException storageException = new ImageStorageException("Storage deletion failed");

        when(carImageValidationService.getImageAndVerifyBelongsToCar(CAR_ID, IMAGE_ID))
                .thenReturn(image);

        doThrow(storageException)
                .when(imageStorageService)
                .delete(FIRST_STORAGE_KEY);

        ImageStorageException thrownException = assertThrows(
                ImageStorageException.class,
                () -> carImageService.deleteImage(CAR_ID, IMAGE_ID, OWNER_ID)
        );

        assertSame(storageException, thrownException);

        verify(metadataPersistenceService, never()).deleteImageMetadata(anyLong(), anyLong(), anyLong());
    }

    private Car createCar() {
        return Car.builder()
                .id(CAR_ID)
                .build();
    }

    private StoredImage createStoredImage(String storageKey, String url, String contentType, long size) {
        return new StoredImage(
                storageKey,
                url,
                contentType,
                size
        );
    }

    private CarImage createExternalCarImage(Long imageId, StoredImage storedImage, boolean primaryImage) {
        return CarImage.builder()
                .id(imageId)
                .car(createCar())
                .storageKey(storedImage.storageKey())
                .url(storedImage.url())
                .contentType(storedImage.contentType())
                .size(storedImage.size())
                .primaryImage(primaryImage)
                .build();
    }

    private CarImage createCarImage(Long imageId, boolean primaryImage) {
        return CarImage.builder()
                .id(imageId)
                .car(createCar())
                .data(new byte[]{1, 2, 3})
                .contentType(MediaType.IMAGE_JPEG_VALUE)
                .size(3L)
                .primaryImage(primaryImage)
                .build();
    }

    private MockMultipartFile createImage(
            String filename,
            String contentType,
            byte[] data
    ) {
        return new MockMultipartFile(
                "files",
                filename,
                contentType,
                data
        );
    }

    @SuppressWarnings("unchecked")
    private ArgumentCaptor<List<StoredImage>> storedImagesCaptor() {
        return ArgumentCaptor.forClass(List.class);
    }
}
