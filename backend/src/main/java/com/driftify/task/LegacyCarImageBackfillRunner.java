package com.driftify.task;

import com.driftify.model.CarImage;
import com.driftify.service.imple.LegacyCarImageBackfillPersistenceService;
import com.driftify.service.storage.ImageStorageService;
import com.driftify.service.storage.ImageUpload;
import com.driftify.service.storage.StoredImage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        name = "application.image-storage.legacy-backfill-enabled",
        havingValue = "true"
)
public class LegacyCarImageBackfillRunner implements ApplicationRunner {
    private final LegacyCarImageBackfillPersistenceService backfillPersistenceService;
    private final ImageStorageService imageStorageService;

    @Override
    public void run(ApplicationArguments args) {
        long initialLegacyImageCount = backfillPersistenceService.countLegacyImages();

        log.info(
                "Starting legacy car-image backfill for {} image(s)",
                initialLegacyImageCount
        );

        long migratedImageCount = 0;

        while (true) {
            CarImage legacyImage = backfillPersistenceService
                    .findNextLegacyImage()
                    .orElse(null);

            if (legacyImage == null) {
                break;
            }

            migrateLegacyImage(legacyImage);
            migratedImageCount++;
        }

        long remainingLegacyImageCount = backfillPersistenceService.countLegacyImages();

        log.info(
                "Legacy car-image backfill completed: migrated={}, remaining={}",
                migratedImageCount,
                remainingLegacyImageCount
        );

        if (remainingLegacyImageCount != 0) {
            throw new IllegalStateException("Legacy car-image backfill did not complete");
        }
    }

    private void migrateLegacyImage(CarImage legacyImage) {
        StoredImage storedImage = imageStorageService.upload(
                new ImageUpload(
                        legacyImage.getData(),
                        "legacy-car-image-" + legacyImage.getId(),
                        legacyImage.getContentType()
                )
        );

        try {
            backfillPersistenceService.replaceLegacyImageData(legacyImage.getId(), storedImage);
        } catch (RuntimeException persistenceException) {
            deleteUploadedImageAfterPersistenceFailure(storedImage, persistenceException);

            throw persistenceException;
        }
    }

    private void deleteUploadedImageAfterPersistenceFailure(StoredImage storedImage, RuntimeException persistenceException) {
        try {
            imageStorageService.delete(storedImage.storageKey());
        } catch (RuntimeException cleanupException) {
            persistenceException.addSuppressed(cleanupException);
        }
    }
}