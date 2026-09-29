package com.driftify.controller;

import com.driftify.model.User;
import com.driftify.model.dto.RenterReviewRequestDTO;
import com.driftify.model.dto.RenterReviewResponseDTO;
import com.driftify.service.RenterReviewService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/renter-reviews")
@RequiredArgsConstructor
@Validated
public class RenterReviewController {

    private final RenterReviewService renterReviewService;

    @PostMapping
    public ResponseEntity<RenterReviewResponseDTO> createReview(
            @Valid @RequestBody RenterReviewRequestDTO requestDTO,
            @AuthenticationPrincipal User user
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(renterReviewService.createReview(user.getId(), requestDTO));
    }

    @GetMapping("/renter/{renterId}")
    public ResponseEntity<Page<RenterReviewResponseDTO>> getReviewsByRenter(
            @PathVariable Long renterId,

            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Page must be zero or greater")
            int page,

            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "Page size must be at least 1")
            @Max(value = 100, message = "Page size must not exceed 100")
            int size
    ) {
        return ResponseEntity.ok(renterReviewService.getReviewsByRenter(renterId, page, size));
    }

    @GetMapping("/my-reviews")
    public ResponseEntity<Page<RenterReviewResponseDTO>> getMyWrittenReviews(
            @AuthenticationPrincipal User user,

            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Page must be zero or greater")
            int page,

            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "Page size must be at least 1")
            @Max(value = 100, message = "Page size must not exceed 100")
            int size
    ) {
        return ResponseEntity.ok(renterReviewService.getReviewsWrittenByOwner(user.getId(), page, size));
    }

    @GetMapping("/my-reviews/{rentalId}")
    public ResponseEntity<RenterReviewResponseDTO> getMyReviewForRental(@PathVariable Long rentalId, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(renterReviewService.getOwnerReviewForRental(rentalId, user.getId()));
    }
}
