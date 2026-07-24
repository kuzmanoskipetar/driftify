package com.driftify.controller;

import com.driftify.model.User;
import com.driftify.model.dto.DashboardResponseDTO;
import com.driftify.model.dto.UserPublicResponseDTO;
import com.driftify.model.dto.UserResponseDTO;
import com.driftify.model.dto.UserUpdateDTO;
import com.driftify.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/me")
    public ResponseEntity<UserResponseDTO> getMyProfile(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(userService.getMyProfile(user.getId()));
    }

    @PutMapping("/me")
    public ResponseEntity<UserResponseDTO> updateMyProfile(
            @RequestBody @Valid UserUpdateDTO updateDTO,
            @AuthenticationPrincipal User user
    ) {
        return ResponseEntity.ok(userService.updateMyProfile(user.getId(), updateDTO));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<UserPublicResponseDTO> getPublicProfile(@PathVariable Long userId) {
        return ResponseEntity.ok(userService.getPublicProfile(userId));
    }

    @GetMapping("/me/dashboard")
    public ResponseEntity<DashboardResponseDTO> getDashboard(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(userService.getDashboard(user.getId()));
    }
}