package com.driftify.service;

import com.driftify.model.dto.RenterReviewRequestDTO;
import com.driftify.model.dto.RenterReviewResponseDTO;
import org.springframework.data.domain.Page;

import java.util.List;

public interface RenterReviewService {

    RenterReviewResponseDTO createReview(Long ownerId, RenterReviewRequestDTO requestDTO);

    List<RenterReviewResponseDTO> getReviewsByRenter(Long renterId);

    Page<RenterReviewResponseDTO> getReviewsByRenterPaginated(Long renterId, int page, int size);

    List<RenterReviewResponseDTO> getReviewsWrittenByOwner(Long ownerId);

    RenterReviewResponseDTO getOwnerReviewForRental(Long rentalId, Long ownerId);
}