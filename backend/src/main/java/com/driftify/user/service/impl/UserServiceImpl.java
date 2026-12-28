package com.driftify.user.service.impl;

import com.driftify.exception.InvalidOperationException;
import com.driftify.car.listing.dto.CarResponseDTO;
import com.driftify.car.listing.mapper.CarResponseMapper;
import com.driftify.car.listing.model.Car;
import com.driftify.car.listing.repository.CarRepository;
import com.driftify.user.model.User;
import com.driftify.user.dto.*;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.rental.repository.RentalRepository;
import com.driftify.payment.repository.PaymentRepository;
import com.driftify.review.repository.CarReviewRepository;
import com.driftify.review.repository.RenterReviewRepository;
import com.driftify.review.repository.projection.RatingStats;
import com.driftify.rental.repository.projection.RentalDashboardStats;
import com.driftify.user.service.UserService;
import com.driftify.user.service.UserValidationService;
import com.driftify.user.repository.UserRepository;
import com.driftify.util.IdentityNormalizer;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Transactional
public class UserServiceImpl implements UserService {
    private final UserRepository userRepository;
    private final RentalRepository rentalRepository;
    private final PaymentRepository paymentRepository;
    private final CarReviewRepository carReviewRepository;
    private final RenterReviewRepository renterReviewRepository;
    private final CarRepository carRepository;
    private final UserValidationService userValidationService;
    private final ModelMapper modelMapper;
    private final CarResponseMapper carResponseMapper;

    @Override
    @Transactional(readOnly = true)
    public UserResponseDTO getMyProfile(Long userId) {
        User user = userValidationService.getUserOrThrow(userId);
        return modelMapper.map(user, UserResponseDTO.class);
    }

    @Override
    public UserResponseDTO updateMyProfile(Long userId, UserUpdateDTO updateDTO) {
        validateProfileUpdateRequest(updateDTO);

        User user = userValidationService.getUserOrThrow(userId);
        updateUserFields(user, updateDTO);

        return modelMapper.map(userRepository.save(user), UserResponseDTO.class);
    }

    @Override
    @Transactional(readOnly = true)
    public UserPublicResponseDTO getPublicProfile(Long userId) {
        User user = userValidationService.getUserOrThrow(userId);

        RatingStats ownerRatingStats = carReviewRepository.findRatingStatsByOwnerId(userId);

        RatingStats renterRatingStats = renterReviewRepository.findRatingStatsByRenterId(userId);

        long completedRentalsAsOwner = rentalRepository.countByCarOwnerIdAndStatus(userId, RentalStatus.COMPLETED);

        long completedRentalsAsRenter = rentalRepository.countByRenterIdAndStatus(userId, RentalStatus.COMPLETED);

        UserPublicResponseDTO responseDTO = modelMapper.map(user, UserPublicResponseDTO.class);

        responseDTO.setReputation(UserReputationDTO.builder()
                .asOwner(buildRoleReputation(ownerRatingStats, completedRentalsAsOwner))
                .asRenter(buildRoleReputation(renterRatingStats, completedRentalsAsRenter))
                .build());

        return responseDTO;
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardResponseDTO getDashboard(Long userId) {
        User user = userValidationService.getUserOrThrow(userId);

        return DashboardResponseDTO.builder()
                .profile(modelMapper.map(user, UserResponseDTO.class))
                .asOwner(buildOwnerStats(userId))
                .asRenter(buildRenterStats(userId))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CarResponseDTO> getMyCars(Long userId, Pageable pageable) {
        userValidationService.verifyUserExists(userId);

        Page<Car> cars = carRepository.findByOwnerIdAndDeletedAtIsNull(userId, pageable);

        return carResponseMapper.toResponse(cars);
    }

    private void validateProfileUpdateRequest(UserUpdateDTO updateDTO) {
        boolean noFieldsProvided = Stream.of(
                updateDTO.getFirstName(),
                updateDTO.getLastName(),
                updateDTO.getPhoneNumber(),
                updateDTO.getProfilePictureURL()
        ).allMatch(Objects::isNull);

        if (noFieldsProvided) {
            throw new InvalidOperationException("At least one profile field must be provided");
        }
    }

    private DashboardResponseDTO.OwnerStats buildOwnerStats(Long userId) {
        RatingStats ratingStats = carReviewRepository.findRatingStatsByOwnerId(userId);
        RentalDashboardStats rentalStats = rentalRepository.findDashboardStatsByCarOwnerId(userId);

        return DashboardResponseDTO.OwnerStats.builder()
                .totalListings(carRepository.countByOwnerIdAndDeletedAtIsNull(userId))
                .pendingRequests(rentalStats.getPendingRequests())
                .upcomingRentals(rentalStats.getUpcomingRentals())
                .ongoingRentals(rentalStats.getOngoingRentals())
                .awaitingCompletion(rentalStats.getAwaitingCompletion())
                .completedRentals(rentalStats.getCompletedRentals())
                .totalRevenue(paymentRepository.calculateNetRevenueForOwner(userId))
                .averageRating(roundRating(ratingStats.getAverageRating()))
                .reviewCount(ratingStats.getReviewCount())
                .build();
    }

    private DashboardResponseDTO.RenterStats buildRenterStats(Long userId) {
        RatingStats ratingStats = renterReviewRepository.findRatingStatsByRenterId(userId);
        RentalDashboardStats rentalStats = rentalRepository.findDashboardStatsByRenterId(userId);

        return DashboardResponseDTO.RenterStats.builder()
                .totalRentalRequests(rentalStats.getTotalRentals())
                .pendingRequests(rentalStats.getPendingRequests())
                .upcomingRentals(rentalStats.getUpcomingRentals())
                .ongoingRentals(rentalStats.getOngoingRentals())
                .awaitingCompletion(rentalStats.getAwaitingCompletion())
                .completedRentals(rentalStats.getCompletedRentals())
                .totalSpent(paymentRepository.calculateNetSpentByRenter(userId))
                .averageRating(roundRating(ratingStats.getAverageRating()))
                .reviewCount(ratingStats.getReviewCount())
                .build();
    }

    private RoleReputationDTO buildRoleReputation(RatingStats ratingStats, long completedRentals) {
        return RoleReputationDTO.builder()
                .averageRating(roundRating(ratingStats.getAverageRating()))
                .reviewCount(ratingStats.getReviewCount())
                .completedRentals(completedRentals)
                .build();
    }

    private Double roundRating(Double rating) {
        if (rating == null) {
            return null;
        }

        return Math.round(rating * 10.0) / 10.0;
    }

    private void updateUserFields(User user, UserUpdateDTO updateDTO) {
        Optional.ofNullable(updateDTO.getFirstName())
                .map(IdentityNormalizer::normalizeName)
                .ifPresent(user::setFirstName);
        Optional.ofNullable(updateDTO.getLastName())
                .map(IdentityNormalizer::normalizeName)
                .ifPresent(user::setLastName);
        updatePhoneNumber(user, updateDTO.getPhoneNumber());
        Optional.ofNullable(updateDTO.getProfilePictureURL())
                .ifPresent(user::setProfilePictureURL);
    }

    private void updatePhoneNumber(User user, String requestedPhoneNumber) {
        if (requestedPhoneNumber == null) {
            return;
        }

        String normalizedPhoneNumber = IdentityNormalizer.normalizePhoneNumber(requestedPhoneNumber);

        if (!Objects.equals(normalizedPhoneNumber, user.getPhoneNumber())) {
            user.setPhoneNumber(normalizedPhoneNumber);
        }
    }
}
