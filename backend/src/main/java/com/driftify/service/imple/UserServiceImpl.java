package com.driftify.service.imple;

import com.driftify.exception.InvalidOperationException;
import com.driftify.exception.PhoneNumberAlreadyExistsException;
import com.driftify.mapper.CarResponseMapper;
import com.driftify.model.Car;
import com.driftify.model.User;
import com.driftify.model.dto.*;
import com.driftify.model.enumeration.RentalStatus;
import com.driftify.repository.*;
import com.driftify.repository.projection.RatingStats;
import com.driftify.service.UserService;
import com.driftify.service.UserValidationService;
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

        return DashboardResponseDTO.OwnerStats.builder()
                .totalListings(carRepository.countByOwnerIdAndDeletedAtIsNull(userId))
                .pendingRequests(rentalRepository.countByCarOwnerIdAndStatus(userId, RentalStatus.PENDING))
                .upcomingRentals(rentalRepository.countByCarOwnerIdAndStatus(userId, RentalStatus.APPROVED))
                .ongoingRentals(rentalRepository.countByCarOwnerIdAndStatus(userId, RentalStatus.PICKED_UP))
                .awaitingCompletion(rentalRepository.countByCarOwnerIdAndStatus(userId, RentalStatus.RETURNED))
                .completedRentals(rentalRepository.countByCarOwnerIdAndStatus(userId, RentalStatus.COMPLETED))
                .totalRevenue(rentalRepository.calculateTotalRevenueForOwner(userId, RentalStatus.COMPLETED))
                .averageRating(roundRating(ratingStats.getAverageRating()))
                .reviewCount(ratingStats.getReviewCount())
                .build();
    }

    private DashboardResponseDTO.RenterStats buildRenterStats(Long userId) {
        RatingStats ratingStats = renterReviewRepository.findRatingStatsByRenterId(userId);

        return DashboardResponseDTO.RenterStats.builder()
                .totalRentalRequests(rentalRepository.countByRenterId(userId))
                .pendingRequests(rentalRepository.countByRenterIdAndStatus(userId, RentalStatus.PENDING))
                .upcomingRentals(rentalRepository.countByRenterIdAndStatus(userId, RentalStatus.APPROVED))
                .ongoingRentals(rentalRepository.countByRenterIdAndStatus(userId, RentalStatus.PICKED_UP))
                .awaitingCompletion(rentalRepository.countByRenterIdAndStatus(userId, RentalStatus.RETURNED))
                .completedRentals(rentalRepository.countByRenterIdAndStatus(userId, RentalStatus.COMPLETED))
                .totalSpent(rentalRepository.calculateTotalSpentByRenterAndStatus(userId, RentalStatus.COMPLETED))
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
        updatePhoneNumber(
                user,
                IdentityNormalizer.normalizePhoneNumber(updateDTO.getPhoneNumber())
        );
        Optional.ofNullable(updateDTO.getProfilePictureURL())
                .ifPresent(user::setProfilePictureURL);
    }

    private void updatePhoneNumber(User user, String newPhoneNumber) {
        if (newPhoneNumber == null || newPhoneNumber.equals(user.getPhoneNumber())) {
            return;
        }

        if (userRepository.existsByPhoneNumberAndIdNot(newPhoneNumber, user.getId())) {
            throw new PhoneNumberAlreadyExistsException("Phone number is already in use");
        }

        user.setPhoneNumber(newPhoneNumber);
        user.setPhoneNumberVerified(false);
    }
}