package com.driftify.service.imple;

import com.driftify.exception.*;
import com.driftify.model.Rental;
import com.driftify.model.Review;
import com.driftify.model.User;
import com.driftify.model.dto.ReviewRequestDTO;
import com.driftify.model.dto.ReviewResponseDTO;
import com.driftify.model.enumeration.RentalStatus;
import com.driftify.repository.CarRepository;
import com.driftify.repository.RentalRepository;
import com.driftify.repository.ReviewRepository;
import com.driftify.repository.projection.RatingStats;
import com.driftify.service.CarValidationService;
import com.driftify.service.ReviewService;
import com.driftify.service.UserValidationService;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional
public class ReviewServiceImpl implements ReviewService {
    private final ReviewRepository reviewRepository;
    private final UserValidationService userValidationService;
    private final CarValidationService carValidationService;
    private final RentalRepository rentalRepository;
    private final CarRepository carRepository;
    private final ModelMapper modelMapper;

    @Override
    public ReviewResponseDTO createReview(Long userId, ReviewRequestDTO reviewRequestDTO) {
        User reviewer = userValidationService.getUserOrThrow(userId);
        Rental rental = findRentalOrThrow(reviewRequestDTO.getRentalId());

        validateReviewEligibility(rental, userId);

        Review savedReview = reviewRepository.save(buildReview(reviewer, rental, reviewRequestDTO));

        updateCarAverageRating(rental.getCar().getId());

        return modelMapper.map(savedReview, ReviewResponseDTO.class);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReviewResponseDTO> getReviewsByCar(Long carId) {
        carValidationService.getCarOrThrow(carId);

        return reviewRepository.findByRental_Car_Id(carId)
                .stream()
                .map(review -> modelMapper.map(review, ReviewResponseDTO.class))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReviewResponseDTO> getReviewsByCarPaginated(Long carId, int page, int size) {
        carValidationService.getCarOrThrow(carId);

        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());

        return reviewRepository.findByRental_Car_Id(carId, pageable)
                .map(review -> modelMapper.map(review, ReviewResponseDTO.class));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReviewResponseDTO> getReviewsByReviewer(Long reviewerId) {
        userValidationService.verifyUserExists(reviewerId);

        return reviewRepository.findByReviewerId(reviewerId)
                .stream()
                .map(review -> modelMapper.map(review, ReviewResponseDTO.class))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ReviewResponseDTO getReviewByRentalAndUser(Long rentalId, Long userId) {

        return reviewRepository.findByRentalIdAndReviewerId(rentalId, userId)
                .map(r -> modelMapper.map(r, ReviewResponseDTO.class))
                .orElseThrow(() -> new ResourceNotFoundException("Review not found for this rental"));
    }

    private void updateCarAverageRating(Long carId) {
        RatingStats stats = calculateRatingStats(carId);

        double averageRating = roundToSingleDecimal(
                Optional.ofNullable(stats.getAverageRating()).orElse(0.0)
        );
        long reviewCount = stats.getReviewCount();

        carRepository.updateRatingStats(carId, averageRating, reviewCount);
    }

    private RatingStats calculateRatingStats(Long carId) {
        return reviewRepository.findRatingStatsByCarId(carId);
    }

    private double roundToSingleDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private void validateReviewEligibility(Rental rental, Long userId) {
        if (!rental.getRenter().getId().equals(userId)) {
            throw new UnauthorizedOperationException("Only the renter can review this rental");
        }
        if (rental.getStatus() != RentalStatus.COMPLETED) {
            throw new InvalidOperationException("Reviews can only be created for completed rentals");
        }
        if (rental.getCar().getOwner().getId().equals(userId)) {
            throw new UnauthorizedOperationException("The car owner cannot review their own rental");
        }
        if (reviewRepository.existsByRentalIdAndReviewerId(rental.getId(), userId)) {
            throw new DuplicateResourceException("You have already reviewed this rental");
        }
    }

    private Review buildReview(User reviewer, Rental rental, ReviewRequestDTO reviewRequestDTO) {
        return Review.builder()
                .rental(rental)
                .reviewer(reviewer)
                .rating(reviewRequestDTO.getRating())
                .comment(reviewRequestDTO.getComment())
                .build();
    }

    private Rental findRentalOrThrow(Long rentalId) {
        return rentalRepository.findById(rentalId)
                .orElseThrow(() -> new RentalNotFoundException("Rental not found"));
    }
}
