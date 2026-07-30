package com.driftify.service;

import com.driftify.model.dto.CarReviewRequestDTO;
import com.driftify.model.dto.CarReviewResponseDTO;
import org.springframework.data.domain.Page;

import java.util.List;

public interface CarReviewService {
    CarReviewResponseDTO createReview(Long userId, CarReviewRequestDTO carReviewRequestDTO);

    List<CarReviewResponseDTO> getReviewsByCar(Long carId);

    Page<CarReviewResponseDTO> getReviewsByCarPaginated(Long carId, int page, int size);

    List<CarReviewResponseDTO> getReviewsByReviewer(Long reviewerId);

    CarReviewResponseDTO getReviewByRentalAndUser(Long rentalId, Long userId);
}
