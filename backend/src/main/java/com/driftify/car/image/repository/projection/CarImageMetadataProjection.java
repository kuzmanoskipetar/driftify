package com.driftify.car.image.repository.projection;

import java.time.LocalDateTime;

public interface CarImageMetadataProjection {

    Long getId();

    String getUrl();

    String getContentType();

    Long getSize();

    boolean isPrimaryImage();

    LocalDateTime getCreatedAt();
}
