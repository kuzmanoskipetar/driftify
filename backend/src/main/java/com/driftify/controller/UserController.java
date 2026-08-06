package com.driftify.controller;

import com.driftify.model.User;
import com.driftify.model.dto.*;
import com.driftify.model.enumeration.SortField;
import com.driftify.service.UserService;
import com.driftify.util.PageableFactory;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
@Validated
public class UserController {

    private final UserService userService;

    @GetMapping("/me")
    public ResponseEntity<UserResponseDTO> getMyProfile(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(userService.getMyProfile(user.getId()));
    }

    @PatchMapping("/me")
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

    @GetMapping("/me/cars")
    public ResponseEntity<Page<CarResponseDTO>> getMyCars(
            @AuthenticationPrincipal User user,

            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Page must be zero or greater")
            int page,

            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "Page size must be at least 1")
            @Max(value = 100, message = "Page size must not exceed 100")
            int size,

            @RequestParam(defaultValue = "created_at") SortField sortBy,
            @RequestParam(defaultValue = "desc") Sort.Direction direction
    ) {
        Pageable pageable = PageableFactory.jpa(page, size, sortBy, direction);

        return ResponseEntity.ok(userService.getMyCars(user.getId(), pageable));
    }
}