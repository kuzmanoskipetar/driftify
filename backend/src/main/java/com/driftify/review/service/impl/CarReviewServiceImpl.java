package com.driftify.review.service.impl;

import com.driftify.exception.*;
import com.driftify.car.listing.model.Car;
import com.driftify.review.model.CarReview;
import com.driftify.rental.model.Rental;
import com.driftify.rental.exception.RentalNotFoundException;
import com.driftify.user.model.User;
import com.driftify.review.dto.CarReviewRequestDTO;
import com.driftify.review.dto.CarReviewResponseDTO;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.review.repository.CarReviewRepository;
import com.driftify.rental.repository.RentalRepository;
import com.driftify.review.repository.projection.RatingStats;
import com.driftify.review.service.CarReviewService;
import com.driftify.car.listing.service.CarValidationService;
import com.driftify.user.service.UserValidationService;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional
public class CarReviewServiceImpl implements CarReviewService {
    private final CarReviewRepository carReviewRepository;
    private final UserValidationService userValidationService;
    private final CarValidationService carValidationService;
    private final RentalRepository rentalRepository;
    private final ModelMapper modelMapper;

    @Override
    public CarReviewResponseDTO createReview(Long userId, CarReviewRequestDTO carReviewRequestDTO) {
        User reviewer = userValidationService.getUserOrThrow(userId);
        Rental rental = findRentalOrThrow(carReviewRequestDTO.getRentalId());

        validateReviewEligibility(rental, userId);

        Car carForRatingUpdate = carValidationService.getCarForUpdateOrThrow(rental.getCar().getId());

        validateReviewDoesNotExist(rental.getId(), userId);

        CarReview savedCarReview = carReviewRepository.saveAndFlush(buildReview(reviewer, rental, carReviewRequestDTO));

        updateCarRatingStatistics(carForRatingUpdate);

        return modelMapper.map(savedCarReview, CarReviewResponseDTO.class);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CarReviewResponseDTO> getReviewsByCar(Long carId, int page, int size) {
        carValidationService.getCarOrThrow(carId);

        Pageable pageable = createReviewHistoryPageable(page, size);

        return carReviewRepository.findByRentalCarId(carId, pageable)
                .map(review -> modelMapper.map(review, CarReviewResponseDTO.class));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CarReviewResponseDTO> getReviewsByReviewer(Long reviewerId, int page, int size) {
        userValidationService.verifyUserExists(reviewerId);

        Pageable pageable = createReviewHistoryPageable(page, size);

        return carReviewRepository.findByReviewerId(reviewerId, pageable)
                .map(review -> modelMapper.map(review, CarReviewResponseDTO.class));
    }

    @Override
    @Transactional(readOnly = true)
    public CarReviewResponseDTO getReviewByRentalAndUser(Long rentalId, Long userId) {

        return carReviewRepository.findByRentalIdAndReviewerId(rentalId, userId)
                .map(r -> modelMapper.map(r, CarReviewResponseDTO.class))
                .orElseThrow(() -> new ResourceNotFoundException("Car review not found for this rental"));
    }

    private void updateCarRatingStatistics(Car car) {
        RatingStats ratingStats = calculateRatingStats(car.getId());

        double averageRating = roundToSingleDecimal(Optional.ofNullable(ratingStats.getAverageRating()).orElse(0.0));

        car.setAverageRating(averageRating);
        car.setReviewCount(ratingStats.getReviewCount());
    }

    private Pageable createReviewHistoryPageable(int page, int size) {
        Sort reviewHistoryOrder = Sort.by(
                Sort.Order.desc("createdAt"),
                Sort.Order.desc("id")
        );

        return PageRequest.of(page, size, reviewHistoryOrder);
    }

    private RatingStats calculateRatingStats(Long carId) {
        return carReviewRepository.findRatingStatsByCarId(carId);
    }

    private double roundToSingleDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private void validateReviewEligibility(Rental rental, Long userId) {
        if (!rental.getRenter().getId().equals(userId)) {
            throw new UnauthorizedOperationException("Only the renter can review the car");
        }
        if (rental.getStatus() != RentalStatus.COMPLETED) {
            throw new InvalidOperationException("Car reviews can only be created for completed rentals");
        }
        if (rental.getCar().getOwner().getId().equals(userId)) {
            throw new UnauthorizedOperationException("The car owner cannot review their own car");
        }
    }

    private void validateReviewDoesNotExist(Long rentalId, Long reviewerId) {
        if (carReviewRepository.existsByRentalIdAndReviewerId(rentalId, reviewerId)) {
            throw new DuplicateResourceException("You have already reviewed this car rental");
        }
    }

    private CarReview buildReview(User reviewer, Rental rental, CarReviewRequestDTO carReviewRequestDTO) {
        return CarReview.builder()
                .rental(rental)
                .reviewer(reviewer)
                .rating(carReviewRequestDTO.getRating())
                .comment(carReviewRequestDTO.getComment())
                .build();
    }

    private Rental findRentalOrThrow(Long rentalId) {
        return rentalRepository.findById(rentalId)
                .orElseThrow(() -> new RentalNotFoundException("Rental not found"));
    }
}
