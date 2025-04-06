package com.driftify.controller;

import com.driftify.model.User;
import com.driftify.model.dto.ReviewRequestDTO;
import com.driftify.model.dto.ReviewResponseDTO;
import com.driftify.service.ReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/reviews")
@RequiredArgsConstructor
public class ReviewController {
    private final ReviewService reviewService;

    @PostMapping
    public ResponseEntity<ReviewResponseDTO> createReview(
            @Valid @RequestBody ReviewRequestDTO reviewRequestDTO,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        Long userId = ((User) userDetails).getId();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reviewService.createReview(userId, reviewRequestDTO));
    }

    @GetMapping("/car/{carId}")
    public ResponseEntity<List<ReviewResponseDTO>> getReviewsByCar(@PathVariable Long carId) {
        return ResponseEntity.ok(reviewService.getReviewsByCar(carId));
    }

    @GetMapping("/car/{carId}/paginated")
    public ResponseEntity<Page<ReviewResponseDTO>> getReviewsByCarPaginated(
            @PathVariable Long carId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return ResponseEntity.ok(reviewService.getReviewsByCarPaginated(carId, page, size));
    }

    @GetMapping("/user/{reviewerId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<ReviewResponseDTO>> getReviewsByReviewer(@PathVariable Long reviewerId) {
        return ResponseEntity.ok(reviewService.getReviewsByReviewer(reviewerId));
    }

    @GetMapping("/my-reviews")
    public ResponseEntity<List<ReviewResponseDTO>> getMyReviews(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        Long userId = ((User) userDetails).getId();
        return ResponseEntity.ok(reviewService.getReviewsByReviewer(userId));
    }

    @GetMapping("/my-reviews/{rentalId}")
    public ResponseEntity<ReviewResponseDTO> getMyReviewForRental(
            @PathVariable Long rentalId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        Long userId = ((User) userDetails).getId();
        return ResponseEntity.ok(reviewService.getReviewByRentalAndUser(rentalId, userId));
    }
}
