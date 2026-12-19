package com.driftify.review.service;

import com.driftify.review.dto.CarReviewRequestDTO;
import com.driftify.review.dto.CarReviewResponseDTO;
import org.springframework.data.domain.Page;

public interface CarReviewService {
    CarReviewResponseDTO createReview(Long userId, CarReviewRequestDTO carReviewRequestDTO);

    Page<CarReviewResponseDTO> getReviewsByCar(Long carId, int page, int size);

    Page<CarReviewResponseDTO> getReviewsByReviewer(Long reviewerId, int page, int size);

    CarReviewResponseDTO getReviewByRentalAndUser(Long rentalId, Long userId);
}
