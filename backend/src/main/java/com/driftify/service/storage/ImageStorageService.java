package com.driftify.service.storage;

public interface ImageStorageService {

    StoredImage upload(ImageUpload imageUpload);

    void delete(String storageKey);
}