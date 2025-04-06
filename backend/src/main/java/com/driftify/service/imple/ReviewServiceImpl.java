package com.driftify.service.imple;

import com.driftify.exception.*;
import com.driftify.model.Car;
import com.driftify.model.Rental;
import com.driftify.model.Review;
import com.driftify.model.User;
import com.driftify.model.dto.ReviewRequestDTO;
import com.driftify.model.dto.ReviewResponseDTO;
import com.driftify.model.enumeration.RentalStatus;
import com.driftify.repository.CarRepository;
import com.driftify.repository.RentalRepository;
import com.driftify.repository.ReviewRepository;
import com.driftify.repository.UserRepository;
import com.driftify.service.ReviewService;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class ReviewServiceImpl implements ReviewService {
    private final ReviewRepository reviewRepository;
    private final UserRepository userRepository;
    private final RentalRepository rentalRepository;
    private final CarRepository carRepository;
    private final ModelMapper modelMapper;

    @Override
    public ReviewResponseDTO createReview(Long userId, ReviewRequestDTO reviewRequestDTO) {
        User reviewer = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found"));

        Rental rental = rentalRepository.findById(reviewRequestDTO.getRentalId())
                .orElseThrow(() -> new RentalNotFoundException("Rental not found"));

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

        Review review = Review.builder()
                .rental(rental)
                .reviewer(reviewer)
                .rating(reviewRequestDTO.getRating())
                .comment(reviewRequestDTO.getComment())
                .build();

        Review savedReview = reviewRepository.save(review);

        updateCarAverageRating(rental.getCar().getId());

        return modelMapper.map(savedReview, ReviewResponseDTO.class);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReviewResponseDTO> getReviewsByCar(Long carId) {
        if (!carRepository.existsById(carId)) {
            throw new CarNotFoundException("Car not found");
        }

        List<Review> reviews = reviewRepository.findByRental_Car_Id(carId);

        return reviews.stream()
                .map(review -> modelMapper.map(review, ReviewResponseDTO.class))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReviewResponseDTO> getReviewsByCarPaginated(Long carId, int page, int size) {
        if (!carRepository.existsById(carId)) {
            throw new CarNotFoundException("Car not found");
        }

        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<Review> reviewPage = reviewRepository.findByRental_Car_Id(carId, pageable);

        return reviewPage.map(review -> modelMapper.map(review, ReviewResponseDTO.class));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReviewResponseDTO> getReviewsByReviewer(Long reviewerId) {
        if (!userRepository.existsById(reviewerId)) {
            throw new UserNotFoundException("User not found");
        }

        List<Review> reviews = reviewRepository.findByReviewerId(reviewerId);

        return reviews.stream()
                .map(review -> modelMapper.map(review, ReviewResponseDTO.class))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ReviewResponseDTO getReviewByRentalAndUser(Long rentalId, Long userId) {
        Review review = reviewRepository.findByRentalIdAndReviewerId(rentalId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found for this rental"));

        return modelMapper.map(review, ReviewResponseDTO.class);
    }

    private void updateCarAverageRating(Long carId) {
        List<Review> carReviews = reviewRepository.findByRental_Car_Id(carId);

        if (carReviews.isEmpty()) {
            return;
        }

        double averageRating = carReviews.stream()
                .mapToInt(Review::getRating)
                .average()
                .orElse(0.0);

        double roundedRating = Math.round(averageRating * 10.0) / 10.0;

        Car car = carRepository.findById(carId)
                .orElseThrow(() -> new CarNotFoundException("Car not found"));

        car.setAverageRating(roundedRating);
        car.setReviewCount(carReviews.size());

        carRepository.save(car);
    }
}
