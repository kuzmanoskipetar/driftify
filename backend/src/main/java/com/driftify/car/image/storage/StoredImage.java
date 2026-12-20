package com.driftify.car.image.storage;

public record StoredImage(
        String storageKey,
        String url,
        String contentType,
        long size
) {
}
