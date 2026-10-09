package com.driftify.service.imple;

import com.driftify.model.CarImage;
import com.driftify.repository.CarImageRepository;
import com.driftify.service.storage.StoredImage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class LegacyCarImageBackfillPersistenceService {
    private final CarImageRepository carImageRepository;

    @Transactional(readOnly = true)
    public long countLegacyImages() {
        return carImageRepository.countByDataIsNotNull();
    }

    @Transactional(readOnly = true)
    public Optional<CarImage> findNextLegacyImage() {
        return carImageRepository.findFirstByDataIsNotNullOrderByIdAsc();
    }

    @Transactional
    public void replaceLegacyImageData(Long imageId, StoredImage storedImage) {
        int updatedRows = carImageRepository.migrateLegacyImageToExternalStorage(
                imageId,
                storedImage.storageKey(),
                storedImage.url(),
                storedImage.contentType(),
                storedImage.size()
        );

        if (updatedRows != 1) {
            throw new IllegalStateException("Legacy image metadata could not be migrated for image: " + imageId);
        }
    }
}