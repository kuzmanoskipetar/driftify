package com.driftify.car.image.storage;

public interface ImageStorageService {

    StoredImage upload(ImageUpload imageUpload);

    void delete(String storageKey);
}
