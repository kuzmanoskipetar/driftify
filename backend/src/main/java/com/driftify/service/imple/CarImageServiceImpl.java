package com.driftify.service.imple;

import com.driftify.exception.ImageLimitExceededException;
import com.driftify.exception.ImageStorageException;
import com.driftify.exception.InvalidImageException;
import com.driftify.model.CarImage;
import com.driftify.model.dto.CarImageResponseDTO;
import com.driftify.model.dto.CarImageUploadResponseDTO;
import com.driftify.repository.CarImageRepository;
import com.driftify.repository.projection.CarImageMetadataProjection;
import com.driftify.service.CarImageService;
import com.driftify.service.CarImageValidationService;
import com.driftify.service.CarValidationService;
import com.driftify.service.storage.ImageStorageService;
import com.driftify.service.storage.ImageUpload;
import com.driftify.service.storage.StoredImage;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CarImageServiceImpl implements CarImageService {
    private final CarImageRepository carImageRepository;
    private final CarValidationService carValidationService;
    private final CarImageValidationService carImageValidationService;
    private final CarImageMetadataPersistenceService metadataPersistenceService;
    private final ImageStorageService imageStorageService;
    private final ModelMapper modelMapper;

    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024;
    private static final int MAX_IMAGES_PER_CAR = 16;
    private static final List<String> ALLOWED_CONTENT_TYPES =
            List.of(
                    "image/jpeg", "image/png", "image/gif",
                    "image/webp", "image/bmp", "image/tiff"
            );

    @Override
    public CarImageUploadResponseDTO uploadImages(Long carId, Long userId, List<MultipartFile> files) {
        validateUploadRequest(files);

        carValidationService.getActiveCarAndVerifyOwner(carId, userId);

        int existingImageCount = carImageRepository.countByCarId(carId);

        List<String> uploadErrors = new ArrayList<>();
        List<ImageUpload> preparedImages = prepareImages(files, uploadErrors);

        validateImageCountLimit(existingImageCount, preparedImages.size());

        List<StoredImage> storedImages = uploadPreparedImages(preparedImages, uploadErrors);

        if (storedImages.isEmpty()) {
            return buildUploadResponse(List.of(), uploadErrors);
        }

        List<CarImage> savedImages = persistImageMetadata(carId, userId, storedImages);

        return buildUploadResponse(savedImages, uploadErrors);
    }

    @Override
    @Transactional(readOnly = true)
    public CarImage getImage(Long carId, Long imageId) {
        carValidationService.getCarOrThrow(carId);

        return carImageValidationService.getImageAndVerifyBelongsToCar(carId, imageId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CarImageResponseDTO> getCarImages(Long carId) {
        carValidationService.getCarOrThrow(carId);

        return carImageRepository
                .findImageMetadataByCarId(carId)
                .stream()
                .map(this::mapImageMetadata)
                .toList();
    }

    @Override
    @Transactional
    public void setPrimaryImage(Long carId, Long imageId, Long userId) {
        carValidationService.getActiveCarForUpdateAndVerifyOwner(carId, userId);

        CarImage image = carImageValidationService.getImageAndVerifyBelongsToCar(carId, imageId);

        if (image.isPrimaryImage()) {
            return;
        }

        demoteCurrentPrimaryImage(carId);

        image.setPrimaryImage(true);
        carImageRepository.save(image);
    }

    @Override
    public void deleteImage(Long carId, Long imageId, Long userId) {
        carValidationService.getActiveCarAndVerifyOwner(carId, userId);

        CarImage image = carImageValidationService.getImageAndVerifyBelongsToCar(carId, imageId);

        deleteFromExternalStorage(image);

        metadataPersistenceService.deleteImageMetadata(carId, imageId, userId);
    }

    private CarImageResponseDTO mapImageMetadata(CarImageMetadataProjection imageMetadata) {
        return CarImageResponseDTO.builder()
                .id(imageMetadata.getId())
                .url(imageMetadata.getUrl())
                .contentType(imageMetadata.getContentType())
                .size(imageMetadata.getSize())
                .primaryImage(imageMetadata.isPrimaryImage())
                .createdAt(imageMetadata.getCreatedAt())
                .build();
    }

    private void validateUploadRequest(List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            throw new InvalidImageException("At least one image file is required");
        }
    }

    private void validateImage(MultipartFile file) {
        if (file.isEmpty()) {
            throw new InvalidImageException("Image file is empty");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new InvalidImageException("Image size exceeds maximum allowed size");
        }

        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new InvalidImageException("File must be an image");
        }

        if (!ALLOWED_CONTENT_TYPES.contains(contentType)) {
            throw new InvalidImageException("Image type is not allowed");
        }
    }

    private void validateImageCountLimit(int existingImageCount, int newValidImageCount) {
        if ((existingImageCount + newValidImageCount) > MAX_IMAGES_PER_CAR) {
            throw new ImageLimitExceededException(
                    "Maximum number of images per car is " + MAX_IMAGES_PER_CAR
            );
        }
    }

    private List<ImageUpload> prepareImages(List<MultipartFile> files, List<String> uploadErrors) {
        List<ImageUpload> preparedImages = new ArrayList<>();

        files.forEach(file -> tryPrepareImage(file, uploadErrors)
                .ifPresent(preparedImages::add));

        return preparedImages;
    }

    private Optional<ImageUpload> tryPrepareImage(MultipartFile file, List<String> uploadErrors) {
        try {
            validateImage(file);

            return Optional.of(new ImageUpload(file.getBytes(), file.getOriginalFilename(), file.getContentType()));
        } catch (InvalidImageException exception) {
            uploadErrors.add(exception.getMessage() + ": " + file.getOriginalFilename());
        } catch (IOException exception) {
            uploadErrors.add("Failed to process image: " + file.getOriginalFilename());
        }

        return Optional.empty();
    }

    private List<StoredImage> uploadPreparedImages(List<ImageUpload> preparedImages, List<String> uploadErrors) {
        List<StoredImage> storedImages = new ArrayList<>();

        preparedImages.forEach(preparedImage -> tryUploadImage(preparedImage, uploadErrors)
                .ifPresent(storedImages::add));

        return storedImages;
    }

    private Optional<StoredImage> tryUploadImage(ImageUpload preparedImage, List<String> uploadErrors) {
        try {
            return Optional.of(imageStorageService.upload(preparedImage));
        } catch (ImageStorageException exception) {
            uploadErrors.add("Failed to store image: " + preparedImage.originalFilename());

            return Optional.empty();
        }
    }

    private List<CarImage> persistImageMetadata(Long carId, Long userId, List<StoredImage> storedImages) {
        try {
            return metadataPersistenceService.saveUploadedImages(carId, userId, storedImages);
        } catch (RuntimeException persistenceException) {
            deleteStoredImagesAfterPersistenceFailure(storedImages, persistenceException);

            throw persistenceException;
        }
    }

    private void deleteStoredImagesAfterPersistenceFailure(List<StoredImage> storedImages, RuntimeException persistenceException) {
        storedImages.forEach(storedImage -> {
            try {
                imageStorageService.delete(storedImage.storageKey());
            } catch (RuntimeException cleanupException) {
                persistenceException.addSuppressed(cleanupException);
            }
        });
    }

    private void deleteFromExternalStorage(CarImage image) {
        if (image.getStorageKey() == null) {
            return;
        }

        imageStorageService.delete(image.getStorageKey());
    }

    private CarImageUploadResponseDTO buildUploadResponse(List<CarImage> savedImages, List<String> errors) {
        List<CarImageResponseDTO> responseDTOs = savedImages
                .stream()
                .map(image -> modelMapper.map(image, CarImageResponseDTO.class))
                .toList();

        String message = errors.isEmpty()
                ? "All images uploaded successfully"
                : "Some images failed to upload: " + String.join(", ", errors);

        return CarImageUploadResponseDTO.builder()
                .images(responseDTOs)
                .message(message)
                .build();
    }

    private void demoteCurrentPrimaryImage(Long carId) {
        carImageRepository.demotePrimaryImageByCarId(carId);
    }
}
