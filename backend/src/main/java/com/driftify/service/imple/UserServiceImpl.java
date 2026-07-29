package com.driftify.service.imple;

import com.driftify.model.User;
import com.driftify.model.dto.*;
import com.driftify.model.enumeration.RentalStatus;
import com.driftify.repository.CarRepository;
import com.driftify.repository.RentalRepository;
import com.driftify.repository.ReviewRepository;
import com.driftify.repository.UserRepository;
import com.driftify.service.UserService;
import com.driftify.service.UserValidationService;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final RentalRepository rentalRepository;
    private final ReviewRepository reviewRepository;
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
        UserPublicResponseDTO publicResponseDTO = modelMapper.map(user, UserPublicResponseDTO.class);

        publicResponseDTO.setAverageRatingAsOwner(reviewRepository.findAverageRatingAsOwner(userId));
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

        return DashboardResponseDTO.OwnerStats.builder()
                .activeListings(carRepository.countByOwnerId(userId))
                .pendingRequests(rentalRepository.countByCarOwnerIdAndStatus(userId, RentalStatus.PENDING))
                .activeRentals(rentalRepository.countByCarOwnerIdAndStatus(userId, RentalStatus.IN_PROGRESS))
                .completedRentals(rentalRepository.countByCarOwnerIdAndStatus(userId, RentalStatus.COMPLETED))
                .totalRevenue(rentalRepository.calculateTotalRevenueForOwner(userId, RentalStatus.COMPLETED))
                .averageRating(reviewRepository.findAverageRatingAsOwner(userId))
                .build();
    }

    private DashboardResponseDTO.RenterStats buildRenterStats(Long userId) {

        return DashboardResponseDTO.RenterStats.builder()
                .activeRentals(rentalRepository.countByRenterIdAndStatus(userId, RentalStatus.IN_PROGRESS))
                .totalRentals(rentalRepository.countByRenterId(userId))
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