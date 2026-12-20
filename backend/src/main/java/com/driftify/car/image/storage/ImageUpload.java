package com.driftify.car.image.storage;

public record ImageUpload(
        byte[] data,
        String originalFilename,
        String contentType
) {
}
