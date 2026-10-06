package com.driftify.service.storage;

public record ImageUpload(
        byte[] data,
        String originalFilename,
        String contentType
) {
}