package com.driftify.service.imple;

import com.driftify.model.User;
import com.driftify.model.dto.*;
import com.driftify.model.enumeration.RentalStatus;
import com.driftify.repository.CarRepository;
import com.driftify.repository.CarReviewRepository;
import com.driftify.repository.RentalRepository;
import com.driftify.repository.UserRepository;
import com.driftify.repository.projection.RatingStats;
import com.driftify.service.UserService;
import com.driftify.service.UserValidationService;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class UserServiceImpl implements UserService {

    private static final Set<RentalStatus> ONGOING_RENTAL_STATUSES = Set.of(RentalStatus.PICKED_UP, RentalStatus.IN_PROGRESS);

    private final UserRepository userRepository;
    private final RentalRepository rentalRepository;
    private final CarReviewRepository carReviewRepository;
    private final CarRepository carRepository;
    private final UserValidationService userValidationService;
    private final ModelMapper modelMapper;

    @Override
    @Transactional(readOnly = true)
    public UserResponseDTO getMyProfile(Long userId) {
        User user = userValidationService.getUserOrThrow(userId);
        return modelMapper.map(user, UserResponseDTO.class);
    }

    @Override
    public UserResponseDTO updateMyProfile(Long userId, UserUpdateDTO updateDTO) {
        User user = userValidationService.getUserOrThrow(userId);
        updateUserFields(user, updateDTO);
        return modelMapper.map(userRepository.save(user), UserResponseDTO.class);
    }

    @Override
    @Transactional(readOnly = true)
    public UserPublicResponseDTO getPublicProfile(Long userId) {
        User user = userValidationService.getUserOrThrow(userId);
        RatingStats ratingStats = carReviewRepository.findRatingStatsByOwnerId(userId);

        UserPublicResponseDTO publicResponseDTO = modelMapper.map(user, UserPublicResponseDTO.class);

        publicResponseDTO.setAverageRatingAsOwner(ratingStats.getAverageRating());
        publicResponseDTO.setReviewCountAsOwner(ratingStats.getReviewCount());
        publicResponseDTO.setCompletedRentalsAsOwner(rentalRepository.countByCarOwnerIdAndStatus(userId, RentalStatus.COMPLETED));

        return publicResponseDTO;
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

        return carRepository.findByOwnerId(userId, pageable)
                .map(car -> modelMapper.map(car, CarResponseDTO.class));
    }

    private DashboardResponseDTO.OwnerStats buildOwnerStats(Long userId) {
        RatingStats ratingStats = carReviewRepository.findRatingStatsByOwnerId(userId);

        return DashboardResponseDTO.OwnerStats.builder()
                .totalListings(carRepository.countByOwnerId(userId))
                .pendingRequests(rentalRepository.countByCarOwnerIdAndStatus(userId, RentalStatus.PENDING))
                .upcomingRentals(rentalRepository.countByCarOwnerIdAndStatus(userId, RentalStatus.APPROVED))
                .ongoingRentals(rentalRepository.countByCarOwnerIdAndStatusIn(userId, ONGOING_RENTAL_STATUSES))
                .awaitingCompletion(rentalRepository.countByCarOwnerIdAndStatus(userId, RentalStatus.RETURNED))
                .completedRentals(rentalRepository.countByCarOwnerIdAndStatus(userId, RentalStatus.COMPLETED))
                .totalRevenue(rentalRepository.calculateTotalRevenueForOwner(userId, RentalStatus.COMPLETED))
                .averageRating(ratingStats.getAverageRating())
                .reviewCount(ratingStats.getReviewCount())
                .build();
    }

    private DashboardResponseDTO.RenterStats buildRenterStats(Long userId) {

        return DashboardResponseDTO.RenterStats.builder()
                .totalRentalRequests(rentalRepository.countByRenterId(userId))
                .pendingRequests(rentalRepository.countByRenterIdAndStatus(userId, RentalStatus.PENDING))
                .upcomingRentals(rentalRepository.countByRenterIdAndStatus(userId, RentalStatus.APPROVED))
                .ongoingRentals(rentalRepository.countByRenterIdAndStatusIn(userId, ONGOING_RENTAL_STATUSES))
                .awaitingCompletion(rentalRepository.countByRenterIdAndStatus(userId, RentalStatus.RETURNED))
                .completedRentals(rentalRepository.countByRenterIdAndStatus(userId, RentalStatus.COMPLETED))
                .totalSpent(rentalRepository.calculateTotalSpentByRenterAndStatus(userId, RentalStatus.COMPLETED))
                .build();
    }

    private void updateUserFields(User user, UserUpdateDTO updateDTO) {
        Optional.ofNullable(updateDTO.getFirstName()).ifPresent(user::setFirstName);
        Optional.ofNullable(updateDTO.getLastName()).ifPresent(user::setLastName);
        Optional.ofNullable(updateDTO.getPhoneNumber()).ifPresent(user::setPhoneNumber);
        Optional.ofNullable(updateDTO.getProfilePictureURL()).ifPresent(user::setProfilePictureURL);
    }
}