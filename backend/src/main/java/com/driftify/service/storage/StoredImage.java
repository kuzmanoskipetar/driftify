package com.driftify.service.storage;

public record StoredImage(
        String storageKey,
        String url,
        String contentType,
        long size
) {
}