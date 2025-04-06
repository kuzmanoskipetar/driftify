package com.driftify.service;

import com.driftify.model.dto.ReviewRequestDTO;
import com.driftify.model.dto.ReviewResponseDTO;

import java.util.List;

public interface ReviewService {
    ReviewResponseDTO createReview(Long userId, ReviewRequestDTO reviewRequestDTO);

    List<ReviewResponseDTO> getReviewsByCar(Long carId);
}
