package com.driftify.controller;

import com.driftify.model.User;
import com.driftify.model.dto.RentalRequestDTO;
import com.driftify.model.dto.RentalResponseDTO;
import com.driftify.model.dto.RentalStatusResponseDTO;
import com.driftify.model.dto.RentalStatusUpdateDTO;
import com.driftify.service.RentalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/rentals")
@RequiredArgsConstructor
@Validated
public class RentalController {
    private final RentalService rentalService;

    @PostMapping
    public ResponseEntity<RentalResponseDTO> createRental(
            @RequestBody @Valid RentalRequestDTO rentalRequestDTO,
            @AuthenticationPrincipal UserDetails userDetails) {
        Long userId = ((User) userDetails).getId();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(rentalService.createRental(userId, rentalRequestDTO));
    }

    @GetMapping("/user")
    public ResponseEntity<List<RentalResponseDTO>> getUserRentals(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        Long userId = ((User) userDetails).getId();
        return ResponseEntity.ok(rentalService.getUserRentals(userId));
    }

    @GetMapping("/owner")
    public ResponseEntity<List<RentalResponseDTO>> getOwnerRentals(
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        Long userId = ((User) userDetails).getId();
        return ResponseEntity.ok(rentalService.getOwnerRentals(userId));
    }

    @GetMapping("/{rentalId}")
    public ResponseEntity<RentalResponseDTO> getRental(
            @PathVariable Long rentalId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        Long userId = ((User) userDetails).getId();
        return ResponseEntity.ok(rentalService.getRentalById(userId, rentalId));
    }

    @PatchMapping("/{rentalId}/status")
    public ResponseEntity<RentalStatusResponseDTO> updateRentalStatus(
            @PathVariable Long rentalId,
            @RequestBody @Valid RentalStatusUpdateDTO updateDTO,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        Long userId = ((User) userDetails).getId();
        return ResponseEntity.ok(rentalService.updateRentalStatus(rentalId, userId, updateDTO));
    }
}