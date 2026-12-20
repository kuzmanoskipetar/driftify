package com.driftify.car.image.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CarImageResponseDTO {
    private Long id;
    private String url;
    private String contentType;
    private Long size;
    private boolean primaryImage;
    private LocalDateTime createdAt;
}
