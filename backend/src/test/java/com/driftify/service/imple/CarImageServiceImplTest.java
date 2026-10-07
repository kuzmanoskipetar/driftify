package com.driftify.service.imple;

import com.driftify.exception.ImageLimitExceededException;
import com.driftify.exception.ImageNotFoundException;
import com.driftify.exception.InvalidImageException;
import com.driftify.model.Car;
import com.driftify.model.CarImage;
import com.driftify.model.dto.CarImageResponseDTO;
import com.driftify.model.dto.CarImageUploadResponseDTO;
import com.driftify.repository.CarImageRepository;
import com.driftify.repository.projection.CarImageMetadataProjection;
import com.driftify.service.CarValidationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CarImageServiceImplTest {

    private static final Long OWNER_ID = 1L;
    private static final Long CAR_ID = 10L;
    private static final Long IMAGE_ID = 100L;
    private static final Long REPLACEMENT_IMAGE_ID = 101L;
    private static final String IMAGE_URL = "https://res.cloudinary.com/test/image/upload/car-image.jpg";

    @Mock
    private CarImageRepository carImageRepository;

    @Mock
    private CarValidationService carValidationService;

    @Mock
    private ModelMapper modelMapper;

    private CarImageServiceImpl carImageService;

    @BeforeEach
    void setUp() {
        carImageService = new CarImageServiceImpl(
                carImageRepository,
                carValidationService,
                modelMapper
        );
    }

    @Test
    void shouldUploadValidImagesAndMakeFirstImagePrimary() {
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

        when(carValidationService.getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(car);

        when(carImageRepository.countByCarId(CAR_ID))
                .thenReturn(0);

        when(carImageRepository.saveAllAndFlush(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(modelMapper.map(any(CarImage.class), eq(CarImageResponseDTO.class)))
                .thenAnswer(invocation -> {
                    CarImage image = invocation.getArgument(0);

                    return CarImageResponseDTO.builder()
                            .contentType(image.getContentType())
                            .size(image.getSize())
                            .primaryImage(image.isPrimaryImage())
                            .build();
                });

        CarImageUploadResponseDTO response = carImageService.uploadImages(
                CAR_ID,
                OWNER_ID,
                List.of(
                        firstImage,
                        secondImage
                )
        );

        ArgumentCaptor<List<CarImage>> imagesCaptor = carImagesCaptor();

        verify(carImageRepository).saveAllAndFlush(imagesCaptor.capture());

        List<CarImage> savedImages = imagesCaptor.getValue();

        assertAll(
                () -> assertEquals(2, savedImages.size()),
                () -> assertSame(car, savedImages.get(0).getCar()),
                () -> assertArrayEquals(
                        new byte[]{1, 2, 3},
                        savedImages.get(0).getData()
                ),
                () -> assertEquals(
                        MediaType.IMAGE_JPEG_VALUE,
                        savedImages.get(0).getContentType()
                ),
                () -> assertEquals(3L, savedImages.get(0).getSize()),
                () -> assertTrue(savedImages.get(0).isPrimaryImage()),
                () -> assertFalse(savedImages.get(1).isPrimaryImage()),
                () -> assertEquals(2, response.getImages().size()),
                () -> assertEquals(
                        "All images uploaded successfully",
                        response.getMessage()
                )
        );
    }

    @Test
    void shouldNotMakeUploadedImagePrimaryWhenCarAlreadyHasImages() {
        Car car = createCar();

        MockMultipartFile image = createImage(
                "new-image.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                new byte[]{1, 2, 3}
        );

        when(carValidationService.getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(car);

        when(carImageRepository.countByCarId(CAR_ID))
                .thenReturn(2);

        when(carImageRepository.saveAllAndFlush(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(modelMapper.map(any(CarImage.class), eq(CarImageResponseDTO.class)))
                .thenReturn(CarImageResponseDTO.builder()
                        .primaryImage(false)
                        .build());

        carImageService.uploadImages(
                CAR_ID,
                OWNER_ID,
                List.of(image)
        );

        ArgumentCaptor<List<CarImage>> imagesCaptor = carImagesCaptor();

        verify(carImageRepository).saveAllAndFlush(imagesCaptor.capture());

        assertFalse(imagesCaptor.getValue().get(0).isPrimaryImage());
    }

    @Test
    void shouldSaveValidImagesAndReportInvalidImages() {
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

        when(carValidationService.getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(car);

        when(carImageRepository.countByCarId(CAR_ID))
                .thenReturn(0);

        when(carImageRepository.saveAllAndFlush(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(modelMapper.map(any(CarImage.class), eq(CarImageResponseDTO.class)))
                .thenReturn(CarImageResponseDTO.builder()
                        .contentType(MediaType.IMAGE_JPEG_VALUE)
                        .primaryImage(true)
                        .build());

        CarImageUploadResponseDTO response = carImageService.uploadImages(
                CAR_ID,
                OWNER_ID,
                List.of(
                        validImage,
                        invalidFile
                )
        );

        ArgumentCaptor<List<CarImage>> imagesCaptor = carImagesCaptor();

        verify(carImageRepository).saveAllAndFlush(imagesCaptor.capture());

        assertAll(
                () -> assertEquals(1, imagesCaptor.getValue().size()),
                () -> assertEquals(1, response.getImages().size()),
                () -> assertTrue(
                        response.getMessage().contains(
                                "File must be an image: document.txt"
                        )
                )
        );
    }

    @Test
    void shouldSkipDatabaseSaveWhenEveryImageIsInvalid() {
        Car car = createCar();

        MockMultipartFile invalidFile = createImage(
                "document.txt",
                MediaType.TEXT_PLAIN_VALUE,
                new byte[]{1, 2, 3}
        );

        when(carValidationService.getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(car);

        when(carImageRepository.countByCarId(CAR_ID))
                .thenReturn(0);

        CarImageUploadResponseDTO response = carImageService.uploadImages(
                CAR_ID,
                OWNER_ID,
                List.of(invalidFile)
        );

        assertAll(
                () -> assertTrue(response.getImages().isEmpty()),
                () -> assertTrue(
                        response.getMessage().contains(
                                "File must be an image: document.txt"
                        )
                )
        );

        verify(carImageRepository, never()).saveAllAndFlush(anyList());

        verifyNoInteractions(modelMapper);
    }

    @Test
    void shouldReportImageProcessingFailureWhenFileCannotBeRead() throws IOException {
        Car car = createCar();

        MultipartFile unreadableImage = mock(MultipartFile.class);

        when(carValidationService.getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(car);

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
                () -> assertTrue(
                        response.getMessage().contains(
                                "Failed to process image: broken.jpg"
                        )
                )
        );

        verify(carImageRepository, never()).saveAllAndFlush(anyList());
    }

    @Test
    void shouldRejectEmptyUploadRequest() {
        when(carValidationService.getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(createCar());

        InvalidImageException exception = assertThrows(
                InvalidImageException.class,
                () -> carImageService.uploadImages(
                        CAR_ID,
                        OWNER_ID,
                        List.of()
                )
        );

        assertEquals(
                "At least one image file is required",
                exception.getMessage()
        );

        verify(carImageRepository, never()).countByCarId(anyLong());
        verify(carImageRepository, never()).saveAllAndFlush(anyList());

        verifyNoInteractions(modelMapper);
    }

    @Test
    void shouldRejectUploadExceedingMaximumImageCount() {
        Car car = createCar();

        MockMultipartFile image = createImage(
                "extra.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                new byte[]{1, 2, 3}
        );

        when(carValidationService.getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID))
                .thenReturn(car);

        when(carImageRepository.countByCarId(CAR_ID))
                .thenReturn(16);

        ImageLimitExceededException exception = assertThrows(
                ImageLimitExceededException.class,
                () -> carImageService.uploadImages(
                        CAR_ID,
                        OWNER_ID,
                        List.of(image)
                )
        );

        assertEquals(
                "Maximum number of images per car is 16",
                exception.getMessage()
        );

        verify(carImageRepository, never()).saveAllAndFlush(anyList());

        verifyNoInteractions(modelMapper);
    }

    @Test
    void shouldReturnImageWhenItBelongsToRequestedCar() {
        CarImage image = createCarImage(IMAGE_ID, true);

        when(carImageRepository.findById(IMAGE_ID))
                .thenReturn(Optional.of(image));

        CarImage result = carImageService.getImage(CAR_ID, IMAGE_ID);

        assertSame(image, result);

        verify(carValidationService).getCarOrThrow(CAR_ID);
    }

    @Test
    void shouldRejectImageBelongingToDifferentCar() {
        CarImage image = CarImage.builder()
                .id(IMAGE_ID)
                .car(Car.builder()
                        .id(999L)
                        .build())
                .build();

        when(carImageRepository.findById(IMAGE_ID))
                .thenReturn(Optional.of(image));

        ImageNotFoundException exception = assertThrows(
                ImageNotFoundException.class,
                () -> carImageService.getImage(CAR_ID, IMAGE_ID)
        );

        assertEquals(
                "Image does not belong to the specified car",
                exception.getMessage()
        );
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
                () -> assertEquals(1, response.size()),
                () -> assertEquals(IMAGE_ID, response.get(0).getId()),
                () -> assertEquals(
                        IMAGE_URL,
                        response.get(0).getUrl()
                ),
                () -> assertEquals(
                        MediaType.IMAGE_JPEG_VALUE,
                        response.get(0).getContentType()
                ),
                () -> assertEquals(3L, response.get(0).getSize()),
                () -> assertTrue(response.get(0).isPrimaryImage()),
                () -> assertEquals(createdAt, response.get(0).getCreatedAt())
        );

        verify(carValidationService).getCarOrThrow(CAR_ID);
    }

    @Test
    void shouldReplaceCurrentPrimaryImage() {
        CarImage image = createCarImage(IMAGE_ID, false);

        when(carImageRepository.findById(IMAGE_ID))
                .thenReturn(Optional.of(image));

        carImageService.setPrimaryImage(CAR_ID, IMAGE_ID, OWNER_ID);

        assertTrue(image.isPrimaryImage());

        verify(carValidationService).getActiveCarForUpdateAndVerifyOwner(CAR_ID, OWNER_ID);

        verify(carImageRepository).demotePrimaryImageByCarId(CAR_ID);
        verify(carImageRepository).save(image);
    }

    @Test
    void shouldDoNothingWhenSelectedImageIsAlreadyPrimary() {
        CarImage image = createCarImage(IMAGE_ID, true);

        when(carImageRepository.findById(IMAGE_ID))
                .thenReturn(Optional.of(image));

        carImageService.setPrimaryImage(CAR_ID, IMAGE_ID, OWNER_ID);

        verify(carImageRepository, never()).demotePrimaryImageByCarId(anyLong());
        verify(carImageRepository, never()).save(any(CarImage.class));
    }

    @Test
    void shouldDeleteSecondaryImageWithoutSelectingReplacement() {
        CarImage image = createCarImage(IMAGE_ID, false);

        when(carImageRepository.findById(IMAGE_ID))
                .thenReturn(Optional.of(image));

        carImageService.deleteImage(CAR_ID, IMAGE_ID, OWNER_ID);

        verify(carImageRepository).delete(image);
        verify(carImageRepository, never()).findReplacementImageId(anyLong(), anyLong());
        verify(carImageRepository, never()).flush();
        verify(carImageRepository, never()).promoteImageToPrimary(anyLong(), anyLong());
    }

    @Test
    void shouldPromoteReplacementAfterDeletingPrimaryImage() {
        CarImage primaryImage = createCarImage(IMAGE_ID, true);

        when(carImageRepository.findById(IMAGE_ID))
                .thenReturn(Optional.of(primaryImage));

        when(carImageRepository.findReplacementImageId(CAR_ID, IMAGE_ID))
                .thenReturn(Optional.of(REPLACEMENT_IMAGE_ID));

        carImageService.deleteImage(CAR_ID, IMAGE_ID, OWNER_ID);

        verify(carImageRepository).delete(primaryImage);
        verify(carImageRepository).flush();

        verify(carImageRepository).promoteImageToPrimary(CAR_ID, REPLACEMENT_IMAGE_ID);
    }

    @Test
    void shouldDeleteLastPrimaryImageWithoutPromotingReplacement() {
        CarImage primaryImage = createCarImage(IMAGE_ID, true);

        when(carImageRepository.findById(IMAGE_ID))
                .thenReturn(Optional.of(primaryImage));

        when(carImageRepository.findReplacementImageId(CAR_ID, IMAGE_ID))
                .thenReturn(Optional.empty());

        carImageService.deleteImage(CAR_ID, IMAGE_ID, OWNER_ID);

        verify(carImageRepository).delete(primaryImage);
        verify(carImageRepository).flush();
        verify(carImageRepository, never()).promoteImageToPrimary(anyLong(), anyLong());
    }

    private Car createCar() {
        return Car.builder()
                .id(CAR_ID)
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
    private ArgumentCaptor<List<CarImage>> carImagesCaptor() {
        return ArgumentCaptor.forClass(List.class);
    }
}
