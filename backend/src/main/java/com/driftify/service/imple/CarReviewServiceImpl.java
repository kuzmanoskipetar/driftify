package com.driftify.service.imple;

import com.driftify.exception.*;
import com.driftify.model.Car;
import com.driftify.model.CarReview;
import com.driftify.model.Rental;
import com.driftify.model.User;
import com.driftify.model.dto.CarReviewRequestDTO;
import com.driftify.model.dto.CarReviewResponseDTO;
import com.driftify.model.enumeration.RentalStatus;
import com.driftify.repository.CarRepository;
import com.driftify.repository.CarReviewRepository;
import com.driftify.repository.RentalRepository;
import com.driftify.repository.projection.RatingStats;
import com.driftify.service.CarReviewService;
import com.driftify.service.CarValidationService;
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
public class CarReviewServiceImpl implements CarReviewService {
    private final CarReviewRepository carReviewRepository;
    private final UserValidationService userValidationService;
    private final CarValidationService carValidationService;
    private final RentalRepository rentalRepository;
    private final CarRepository carRepository;
    private final ModelMapper modelMapper;

    @Override
    public CarReviewResponseDTO createReview(Long userId, CarReviewRequestDTO carReviewRequestDTO) {
        User reviewer = userValidationService.getUserOrThrow(userId);
        Rental rental = findRentalOrThrow(carReviewRequestDTO.getRentalId());

        validateReviewEligibility(rental, userId);

        Car carForRatingUpdate = findCarForRatingUpdateOrThrow(rental.getCar().getId());

        validateReviewDoesNotExist(rental.getId(), userId);

        CarReview savedCarReview = carReviewRepository.saveAndFlush(buildReview(reviewer, rental, carReviewRequestDTO));

        updateCarRatingStatistics(carForRatingUpdate);

        return modelMapper.map(savedCarReview, CarReviewResponseDTO.class);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CarReviewResponseDTO> getReviewsByCar(Long carId) {
        carValidationService.getCarOrThrow(carId);

        return carReviewRepository.findByRentalCarId(carId)
                .stream()
                .map(carReview -> modelMapper.map(carReview, CarReviewResponseDTO.class))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CarReviewResponseDTO> getReviewsByCarPaginated(Long carId, int page, int size) {
        carValidationService.getCarOrThrow(carId);

        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());

        return carReviewRepository.findByRentalCarId(carId, pageable)
                .map(carReview -> modelMapper.map(carReview, CarReviewResponseDTO.class));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CarReviewResponseDTO> getReviewsByReviewer(Long reviewerId) {
        userValidationService.verifyUserExists(reviewerId);

        return carReviewRepository.findByReviewerId(reviewerId)
                .stream()
                .map(carReview -> modelMapper.map(carReview, CarReviewResponseDTO.class))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CarReviewResponseDTO getReviewByRentalAndUser(Long rentalId, Long userId) {

        return carReviewRepository.findByRentalIdAndReviewerId(rentalId, userId)
                .map(r -> modelMapper.map(r, CarReviewResponseDTO.class))
                .orElseThrow(() -> new ResourceNotFoundException("Car review not found for this rental"));
    }

    private Car findCarForRatingUpdateOrThrow(Long carId) {
        return carRepository.findByIdForRatingUpdate(carId)
                .orElseThrow(() -> new CarNotFoundException("Car not found"));
    }

    private void updateCarRatingStatistics(Car car) {
        RatingStats ratingStats = calculateRatingStats(car.getId());

        double averageRating = roundToSingleDecimal(Optional.ofNullable(ratingStats.getAverageRating()).orElse(0.0));

        car.setAverageRating(averageRating);
        car.setReviewCount(ratingStats.getReviewCount());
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
