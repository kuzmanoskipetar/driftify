package com.driftify.model.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CarImageResponseDTO {
    private Long id;
    private String contentType;
    private Long size;
    private boolean primaryImage;
    private LocalDateTime createdAt;
}
