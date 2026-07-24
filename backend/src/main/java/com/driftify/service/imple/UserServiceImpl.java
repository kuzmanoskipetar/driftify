package com.driftify.service.imple;

import com.driftify.model.User;
import com.driftify.model.dto.UserPublicResponseDTO;
import com.driftify.model.dto.UserResponseDTO;
import com.driftify.model.dto.UserUpdateDTO;
import com.driftify.model.enumeration.RentalStatus;
import com.driftify.repository.RentalRepository;
import com.driftify.repository.ReviewRepository;
import com.driftify.repository.UserRepository;
import com.driftify.service.UserService;
import com.driftify.service.UserValidationService;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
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

    private void updateUserFields(User user, UserUpdateDTO updateDTO) {
        Optional.ofNullable(updateDTO.getFirstName()).ifPresent(user::setFirstName);
        Optional.ofNullable(updateDTO.getLastName()).ifPresent(user::setLastName);
        Optional.ofNullable(updateDTO.getPhoneNumber()).ifPresent(user::setPhoneNumber);
        Optional.ofNullable(updateDTO.getProfilePictureURL()).ifPresent(user::setProfilePictureURL);
    }
}