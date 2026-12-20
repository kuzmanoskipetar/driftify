package com.driftify.service;

import com.driftify.car.dto.CarResponseDTO;
import com.driftify.model.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface UserService {
    UserResponseDTO getMyProfile(Long userId);

    UserResponseDTO updateMyProfile(Long userId, UserUpdateDTO updateDTO);

    UserPublicResponseDTO getPublicProfile(Long userId);

    DashboardResponseDTO getDashboard(Long userId);

    Page<CarResponseDTO> getMyCars(Long userId, Pageable pageable);
}
