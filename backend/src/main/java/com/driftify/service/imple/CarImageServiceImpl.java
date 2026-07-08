package com.driftify.service.imple;

import com.driftify.exception.ImageLimitExceededException;
import com.driftify.exception.ImageNotFoundException;
import com.driftify.exception.InvalidImageException;
import com.driftify.model.Car;
import com.driftify.model.CarImage;
import com.driftify.model.dto.CarImageResponseDTO;
import com.driftify.model.dto.CarImageUploadResponseDTO;
import com.driftify.repository.CarImageRepository;
import com.driftify.service.CarImageService;
import com.driftify.service.CarValidationService;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class CarImageServiceImpl implements CarImageService {
    private final CarImageRepository carImageRepository;
    private final CarValidationService carValidationService;
    private final ModelMapper modelMapper;

    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024;
    private static final int MAX_IMAGES_PER_CAR = 16;
    private static final List<String> ALLOWED_CONTENT_TYPES = List.of("image/jpeg", "image/png", "image/gif", "image/webp", "image/bmp", "image/tiff");

    @Override
    public CarImageUploadResponseDTO uploadImages(Long carId, Long userId, List<MultipartFile> files) {
        Car car = carValidationService.getCarAndVerifyOwner(carId, userId);

        validateImageCountLimit(carId, files.size());

        List<CarImage> savedImages = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        for (MultipartFile file : files) {
            processImageFile(file, car, savedImages, errors);
        }

        return buildUploadResponse(savedImages, errors);
    }

    @Override
    @Transactional(readOnly = true)
    public CarImage getImage(Long carId, Long imageId) {
        carValidationService.getCarOrThrow(carId);

        CarImage image = carImageRepository.findById(imageId)
                .orElseThrow(() -> new ImageNotFoundException("Image not found"));

        if (!image.getCar().getId().equals(carId)) {
            throw new ImageNotFoundException("Image does not belong to the specified car");
        }

        return image;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CarImageResponseDTO> getCarImages(Long carId) {
        carValidationService.getCarOrThrow(carId);

        return carImageRepository.findByCarId(carId)
                .stream()
                .map(image -> modelMapper.map(image, CarImageResponseDTO.class))
                .collect(Collectors.toList());
    }

    @Override
    public void setPrimaryImage(Long carId, Long imageId, Long userId) {
        carValidationService.getCarAndVerifyOwner(carId, userId);

        CarImage image = getImageAndVerifyBelongsToCar(carId, imageId);

        if (image.isPrimaryImage()) {
            return;
        }

        demoteCurrentPrimaryImage(carId);

        image.setPrimaryImage(true);
        carImageRepository.save(image);
    }

    @Override
    public void deleteImage(Long carId, Long imageId, Long userId) {
        carValidationService.getCarAndVerifyOwner(carId, userId);

        CarImage image = getImageAndVerifyBelongsToCar(carId, imageId);

        if (carImageRepository.countByCarId(carId) <= 1) {
            throw new InvalidImageException("Cannot delete the only image. Cars must have at least one image");
        }

        if (image.isPrimaryImage()) {
            promotePrimaryImage(carId, imageId);
        }

        carImageRepository.delete(image);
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

    private void validateImageCountLimit(Long carId, int newFileCount) {
        int current = carImageRepository.countByCarId(carId);
        if (current + newFileCount > MAX_IMAGES_PER_CAR) {
            throw new ImageLimitExceededException(
                    "Maximum number of images per car is " + MAX_IMAGES_PER_CAR);
        }
    }

    private void processImageFile(MultipartFile file, Car car, List<CarImage> savedImages, List<String> errors) {
        try {
            validateImage(file);

            boolean setPrimary = carImageRepository.countByCarId(car.getId()) == 0 && savedImages.isEmpty();
            CarImage image = CarImage.builder()
                    .car(car)
                    .data(file.getBytes())
                    .contentType(file.getContentType())
                    .size(file.getSize())
                    .primaryImage(setPrimary)
                    .build();

            savedImages.add(carImageRepository.saveAndFlush(image));

        } catch (IOException e) {
            errors.add("Failed to process image: " + file.getOriginalFilename());
        } catch (InvalidImageException e) {
            errors.add(e.getMessage() + ": " + file.getOriginalFilename());
        }
    }

    private CarImageUploadResponseDTO buildUploadResponse(List<CarImage> savedImages, List<String> errors) {
        List<CarImageResponseDTO> responseDTOs = savedImages
                .stream()
                .map(image -> modelMapper.map(image, CarImageResponseDTO.class))
                .collect(Collectors.toList());

        String message = errors.isEmpty()
                ? "All images uploaded successfully"
                : "Some images failed to upload: " + String.join(", ", errors);

        return CarImageUploadResponseDTO.builder()
                .images(responseDTOs)
                .message(message)
                .build();
    }

    private CarImage getImageAndVerifyBelongsToCar(Long carId, Long imageId) {
        CarImage image = carImageRepository.findById(imageId)
                .orElseThrow(() -> new ImageNotFoundException("Image not found"));

        if (!image.getCar().getId().equals(carId)) {
            throw new ImageNotFoundException("Image does not belong to the specified car");
        }

        return image;
    }

    private void promotePrimaryImage(Long carId, Long imageId) {
        carImageRepository.findByCarId(carId)
                .stream()
                .filter(img -> !img.getId().equals(imageId))
                .findFirst()
                .ifPresent(newPrimary -> {
                    newPrimary.setPrimaryImage(true);
                    carImageRepository.save(newPrimary);
                });
    }

    private void demoteCurrentPrimaryImage(Long carId) {
        carImageRepository.findByCarIdAndPrimaryImageTrue(carId)
                .ifPresent(currentPrimary -> {
                    currentPrimary.setPrimaryImage(false);
                    carImageRepository.save(currentPrimary);
                });
    }
}
