package com.driftify.repository.projection;

import java.time.LocalDateTime;

public interface CarImageMetadataProjection {

    Long getId();

    String getContentType();

    Long getSize();

    boolean isPrimaryImage();

    LocalDateTime getCreatedAt();
}