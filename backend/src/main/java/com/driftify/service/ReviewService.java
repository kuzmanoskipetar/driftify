package com.driftify.service;

import com.driftify.model.dto.ReviewRequestDTO;
import com.driftify.model.dto.ReviewResponseDTO;
import org.springframework.data.domain.Page;

import java.util.List;

public interface ReviewService {
    ReviewResponseDTO createReview(Long userId, ReviewRequestDTO reviewRequestDTO);

    List<ReviewResponseDTO> getReviewsByCar(Long carId);

    Page<ReviewResponseDTO> getReviewsByCarPaginated(Long carId, int page, int size);

    List<ReviewResponseDTO> getReviewsByReviewer(Long reviewerId);

    ReviewResponseDTO getReviewByRentalAndUser(Long rentalId, Long userId);
}
