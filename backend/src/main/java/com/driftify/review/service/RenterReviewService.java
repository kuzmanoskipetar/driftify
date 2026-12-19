package com.driftify.review.service;

import com.driftify.review.dto.RenterReviewRequestDTO;
import com.driftify.review.dto.RenterReviewResponseDTO;
import org.springframework.data.domain.Page;

public interface RenterReviewService {

    RenterReviewResponseDTO createReview(Long ownerId, RenterReviewRequestDTO requestDTO);

    Page<RenterReviewResponseDTO> getReviewsByRenter(Long renterId, int page, int size);

    Page<RenterReviewResponseDTO> getReviewsWrittenByOwner(Long ownerId, int page, int size);

    RenterReviewResponseDTO getOwnerReviewForRental(Long rentalId, Long ownerId);
}
