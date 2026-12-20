package com.driftify.car.image.service;

import com.driftify.car.image.dto.CarImageResponseDTO;
import com.driftify.car.image.dto.CarImageUploadResponseDTO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface CarImageService {
    CarImageUploadResponseDTO uploadImages(Long carId, Long userId, List<MultipartFile> files);

    List<CarImageResponseDTO> getCarImages(Long carId);

    void setPrimaryImage(Long carId, Long imageId, Long userId);

    void deleteImage(Long carId, Long imageId, Long userId);
}
