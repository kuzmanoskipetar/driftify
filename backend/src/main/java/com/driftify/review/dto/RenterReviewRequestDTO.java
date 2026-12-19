package com.driftify.review.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RenterReviewRequestDTO {

    @Schema(
            description = "Identifier of the completed rental whose renter is being reviewed",
            example = "108"
    )
    @NotNull(message = "Rental ID is required")
    private Long rentalId;

    @Schema(
            description = "Overall renter rating from 1 to 5",
            example = "5",
            minimum = "1",
            maximum = "5"
    )
    @NotNull(message = "Rating is required")
    @Min(value = 1, message = "Rating must be between 1 and 5")
    @Max(value = 5, message = "Rating must be between 1 and 5")
    private Integer rating;

    @Schema(
            description = "Optional written renter review with at most 2000 characters",
            example = "Communicated clearly and returned the car in excellent condition.",
            maxLength = 2000
    )
    @Size(
            max = 2000,
            message = "Review comment must not exceed 2000 characters"
    )
    private String comment;
}
