package com.driftify.service.imple;

import com.driftify.exception.ImageNotFoundException;
import com.driftify.model.CarImage;
import com.driftify.repository.CarImageRepository;
import com.driftify.service.CarImageValidationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CarImageValidationServiceImpl implements CarImageValidationService {
    private final CarImageRepository carImageRepository;

    @Override
    @Transactional(readOnly = true)
    public CarImage getImageAndVerifyBelongsToCar(Long carId, Long imageId) {
        CarImage image = carImageRepository.findById(imageId)
                .orElseThrow(() -> new ImageNotFoundException("Image not found"));

        if (!image.getCar().getId().equals(carId)) {
            throw new ImageNotFoundException("Image does not belong to the specified car");
        }

        return image;
    }
}
