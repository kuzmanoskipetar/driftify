package com.driftify.car.image.storage.cloudinary;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.driftify.car.image.storage.exception.ImageStorageException;
import com.driftify.car.image.storage.ImageStorageService;
import com.driftify.car.image.storage.ImageUpload;
import com.driftify.car.image.storage.StoredImage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CloudinaryImageStorageService implements ImageStorageService {
    private static final String STORAGE_FOLDER = "driftify/cars";

    private final Cloudinary cloudinary;

    @Override
    public StoredImage upload(ImageUpload imageUpload) {
        Map<?, ?> uploadResult;

        try {
            uploadResult = cloudinary
                    .uploader()
                    .upload(
                            imageUpload.data(),
                            ObjectUtils.asMap(
                                    "resource_type", "image",
                                    "asset_folder", STORAGE_FOLDER,
                                    "filename_override", imageUpload.originalFilename(),
                                    "overwrite", false
                            )
                    );
        } catch (IOException | RuntimeException exception) {
            throw new ImageStorageException(
                    "Failed to upload image to external storage",
                    exception
            );
        }

        return new StoredImage(
                getRequiredString(uploadResult, "public_id"),
                getRequiredString(uploadResult, "secure_url"),
                imageUpload.contentType(),
                getRequiredLong(uploadResult, "bytes")
        );
    }

    @Override
    public void delete(String storageKey) {
        Map<?, ?> deletionResult;

        try {
            deletionResult = cloudinary
                    .uploader()
                    .destroy(
                            storageKey,
                            ObjectUtils.asMap(
                                    "resource_type", "image",
                                    "invalidate", true
                            )
                    );
        } catch (IOException | RuntimeException exception) {
            throw new ImageStorageException(
                    "Failed to delete image from external storage",
                    exception
            );
        }

        String result = getRequiredString(deletionResult, "result");

        if (!result.equals("ok") && !result.equals("not found")) {
            throw new ImageStorageException(
                    "External storage returned an unexpected deletion result"
            );
        }
    }

    private String getRequiredString(Map<?, ?> result, String fieldName) {
        Object value = result.get(fieldName);

        if (value instanceof String stringValue && !stringValue.isBlank()) {
            return stringValue;
        }

        throw new ImageStorageException(
                "External storage response is missing field: " + fieldName
        );
    }

    private long getRequiredLong(Map<?, ?> result, String fieldName) {
        Object value = result.get(fieldName);

        if (value instanceof Number numberValue) {
            return numberValue.longValue();
        }

        throw new ImageStorageException(
                "External storage response is missing field: " + fieldName
        );
    }
}
