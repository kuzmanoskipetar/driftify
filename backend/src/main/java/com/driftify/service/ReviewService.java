package com.driftify.service;

import com.driftify.model.dto.ReviewRequestDTO;
import com.driftify.model.dto.ReviewResponseDTO;

public interface ReviewService {
    ReviewResponseDTO createReview(Long userId, ReviewRequestDTO reviewRequestDTO);
}
