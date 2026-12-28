package com.driftify.car.image.service.impl;

import com.driftify.car.image.exception.ImageLimitExceededException;
import com.driftify.car.listing.model.Car;
import com.driftify.car.image.model.CarImage;
import com.driftify.car.image.repository.CarImageRepository;
import com.driftify.car.image.service.CarImageValidationService;
import com.driftify.car.listing.service.CarValidationService;
import com.driftify.car.image.storage.StoredImage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CarImageMetadataPersistenceService {

    private static final int MAX_IMAGES_PER_CAR = 16;

    private final CarImageRepository carImageRepository;
    private final CarValidationService carValidationService;
    private final CarImageValidationService carImageValidationService;

    @Transactional
    public List<CarImage> saveUploadedImages(Long carId, Long userId, List<StoredImage> storedImages) {
        if (storedImages.isEmpty()) {
            return List.of();
        }

        Car car = carValidationService.getActiveCarForUpdateAndVerifyOwner(carId, userId);

        int existingImageCount = carImageRepository.countByCarId(carId);

        validateImageCountLimit(existingImageCount, storedImages.size());

        List<CarImage> imagesToSave = buildCarImages(car, existingImageCount, storedImages);

        return carImageRepository.saveAllAndFlush(imagesToSave);
    }

    @Transactional
    public void deleteImageMetadata(Long carId, Long imageId, Long userId) {
        carValidationService.getActiveCarForUpdateAndVerifyOwner(carId, userId);

        CarImage image = carImageValidationService.getImageAndVerifyBelongsToCar(carId, imageId);

        if (!image.isPrimaryImage()) {
            carImageRepository.delete(image);
            return;
        }

        Long replacementImageId = carImageRepository
                .findReplacementImageId(carId, imageId)
                .orElse(null);

        carImageRepository.delete(image);
        carImageRepository.flush();

        if (replacementImageId != null) {
            carImageRepository.promoteImageToPrimary(carId, replacementImageId);
        }
    }

    private List<CarImage> buildCarImages(Car car, int existingImageCount, List<StoredImage> storedImages) {
        List<CarImage> images = new ArrayList<>(storedImages.size());

        for (int i = 0; i < storedImages.size(); i++) {
            StoredImage storedImage = storedImages.get(i);

            boolean setAsPrimary = existingImageCount == 0 && i == 0;

            images.add(buildCarImage(car, storedImage, setAsPrimary));
        }

        return images;
    }

    private CarImage buildCarImage(Car car, StoredImage storedImage, boolean primaryImage) {
        return CarImage.builder()
                .car(car)
                .storageKey(storedImage.storageKey())
                .url(storedImage.url())
                .contentType(storedImage.contentType())
                .size(storedImage.size())
                .primaryImage(primaryImage)
                .build();
    }

    private void validateImageCountLimit(int existingImageCount, int newImageCount) {
        if ((existingImageCount + newImageCount) > MAX_IMAGES_PER_CAR) {
            throw new ImageLimitExceededException(
                    "Maximum number of images per car is " + MAX_IMAGES_PER_CAR
            );
        }
    }
}
