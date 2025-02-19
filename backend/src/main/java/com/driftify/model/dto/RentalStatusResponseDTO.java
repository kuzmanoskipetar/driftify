package com.driftify.model.dto;

import com.driftify.model.enumeration.RentalStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RentalStatusResponseDTO {
    private RentalStatus oldStatus;
    private RentalStatus newStatus;
    private LocalDateTime updatedAt;
}