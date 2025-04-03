package com.driftify.service.imple;

import com.driftify.exception.CarNotFoundException;
import com.driftify.exception.ImageLimitExceededException;
import com.driftify.exception.InvalidImageException;
import com.driftify.exception.UnauthorizedOperationException;
import com.driftify.model.Car;
import com.driftify.model.CarImage;
import com.driftify.model.dto.CarImageResponseDTO;
import com.driftify.model.dto.CarImageUploadResponseDTO;
import com.driftify.repository.CarImageRepository;
import com.driftify.repository.CarRepository;
import com.driftify.service.CarImageService;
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
    private final CarRepository carRepository;
    private final ModelMapper modelMapper;

    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024;
    private static final int MAX_IMAGES_PER_CAR = 16;
    private static final List<String> ALLOWED_CONTENT_TYPES = List.of("image/jpeg", "image/png", "image/gif", "image/webp", "image/bmp", "image/tiff");

    @Override
    public CarImageUploadResponseDTO uploadImages(Long carId, Long userId, List<MultipartFile> files) {
        Car car = carRepository.findById(carId)
                .orElseThrow(() -> new CarNotFoundException("Car with ID: " + carId + " does not exist"));

        if (!car.getOwner().getId().equals(userId)) {
            throw new UnauthorizedOperationException("You do not own this car");
        }

        int currentImageCount = carImageRepository.countByCarId(carId);
        if (currentImageCount + files.size() > MAX_IMAGES_PER_CAR) {
            throw new ImageLimitExceededException("Maximum number of images per car is " + MAX_IMAGES_PER_CAR);
        }

        List<CarImage> savedImages = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        for (MultipartFile file : files) {
            try {
                validateImage(file);

                boolean setPrimary = currentImageCount == 0 && savedImages.isEmpty();

                CarImage image = CarImage.builder()
                        .car(car)
                        .data(file.getBytes())
                        .contentType(file.getContentType())
                        .size(file.getSize())
                        .primaryImage(setPrimary)
                        .build();

                savedImages.add(carImageRepository.save(image));
            } catch (IOException e) {
                errors.add("Failed to process image: " + file.getOriginalFilename());
            } catch (InvalidImageException e) {
                errors.add(e.getMessage() + ": " + file.getOriginalFilename());
            }
        }

        List<CarImageResponseDTO> responseDTOs = savedImages.stream()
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
}
