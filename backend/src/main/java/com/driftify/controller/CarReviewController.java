package com.driftify.controller;

import com.driftify.model.User;
import com.driftify.model.dto.CarReviewRequestDTO;
import com.driftify.model.dto.CarReviewResponseDTO;
import com.driftify.service.CarReviewService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/reviews")
@RequiredArgsConstructor
@Validated
public class CarReviewController {
    private final CarReviewService carReviewService;

    @PostMapping
    public ResponseEntity<CarReviewResponseDTO> createReview(
            @Valid @RequestBody CarReviewRequestDTO carReviewRequestDTO,
            @AuthenticationPrincipal User user
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(carReviewService.createReview(user.getId(), carReviewRequestDTO));
    }

    @GetMapping("/car/{carId}")
    public ResponseEntity<List<CarReviewResponseDTO>> getReviewsByCar(@PathVariable Long carId) {
        return ResponseEntity.ok(carReviewService.getReviewsByCar(carId));
    }

    @GetMapping("/car/{carId}/paginated")
    public ResponseEntity<Page<CarReviewResponseDTO>> getReviewsByCarPaginated(
            @PathVariable Long carId,

            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Page must be zero or greater")
            int page,

            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "Page size must be at least 1")
            @Max(value = 100, message = "Page size must not exceed 100")
            int size
    ) {
        return ResponseEntity.ok(carReviewService.getReviewsByCarPaginated(carId, page, size));
    }

    @GetMapping("/user/{reviewerId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<CarReviewResponseDTO>> getReviewsByReviewer(@PathVariable Long reviewerId) {
        return ResponseEntity.ok(carReviewService.getReviewsByReviewer(reviewerId));
    }

    @GetMapping("/my-reviews")
    public ResponseEntity<List<CarReviewResponseDTO>> getMyReviews(
            @AuthenticationPrincipal User user
    ) {
        return ResponseEntity.ok(carReviewService.getReviewsByReviewer(user.getId()));
    }

    @GetMapping("/my-reviews/{rentalId}")
    public ResponseEntity<CarReviewResponseDTO> getMyReviewForRental(
            @PathVariable Long rentalId,
            @AuthenticationPrincipal User user
    ) {
        return ResponseEntity.ok(carReviewService.getReviewByRentalAndUser(rentalId, user.getId()));
    }
}
