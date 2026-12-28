package com.driftify.user.service;

import com.driftify.car.listing.dto.CarResponseDTO;
import com.driftify.user.dto.DashboardResponseDTO;
import com.driftify.user.dto.UserPublicResponseDTO;
import com.driftify.user.dto.UserResponseDTO;
import com.driftify.user.dto.UserUpdateDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface UserService {
    UserResponseDTO getMyProfile(Long userId);

    UserResponseDTO updateMyProfile(Long userId, UserUpdateDTO updateDTO);

    UserPublicResponseDTO getPublicProfile(Long userId);

    DashboardResponseDTO getDashboard(Long userId);

    Page<CarResponseDTO> getMyCars(Long userId, Pageable pageable);
}
