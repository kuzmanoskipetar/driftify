package com.driftify.controller;

import com.driftify.exception.InvalidSortDirectionException;
import com.driftify.model.User;
import com.driftify.model.dto.*;
import com.driftify.model.enumeration.SortField;
import com.driftify.service.UserService;
import com.driftify.util.PageableFactory;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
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

    @GetMapping("/me/cars")
    public ResponseEntity<Page<CarResponseDTO>> getMyCars(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction
    ) {
        Sort.Direction sortDirection;
        try {
            sortDirection = Sort.Direction.fromString(direction.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidSortDirectionException("Direction must be either 'ASC' or 'DESC'");
        }

        SortField sortField = SortField.fromString(sortBy);
        Pageable pageable = PageRequest.of(page, size,
                Sort.by(sortDirection, sortField.getJpaName()));

        return ResponseEntity.ok(userService.getMyCars(user.getId(), pageable));
    }
}