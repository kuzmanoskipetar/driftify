package com.driftify.model.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CarImageUploadResponseDTO {
    private List<CarImageResponseDTO> images;
    private String message;
}
