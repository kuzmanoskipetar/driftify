package com.driftify.service;

import com.driftify.model.dto.DashboardResponseDTO;
import com.driftify.model.dto.UserPublicResponseDTO;
import com.driftify.model.dto.UserResponseDTO;
import com.driftify.model.dto.UserUpdateDTO;

public interface UserService {
    UserResponseDTO getMyProfile(Long userId);

    UserResponseDTO updateMyProfile(Long userId, UserUpdateDTO updateDTO);

    UserPublicResponseDTO getPublicProfile(Long userId);

    DashboardResponseDTO getDashboard(Long userId);
}