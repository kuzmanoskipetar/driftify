package com.driftify.service;

import com.driftify.model.CarImage;
import com.driftify.model.dto.CarImageResponseDTO;
import com.driftify.model.dto.CarImageUploadResponseDTO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface CarImageService {
    CarImageUploadResponseDTO uploadImages(Long carId, Long userId, List<MultipartFile> files);

    CarImage getImage(Long carId, Long imageId);

    List<CarImageResponseDTO> getCarImages(Long carId);

    void setPrimaryImage(Long carId, Long imageId, Long userId);

    void deleteImage(Long carId, Long imageId, Long userId);
}
