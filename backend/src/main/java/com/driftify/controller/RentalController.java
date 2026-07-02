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
            @AuthenticationPrincipal User user) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(rentalService.createRental(user.getId(), rentalRequestDTO));
    }

    @GetMapping("/user")
    public ResponseEntity<List<RentalResponseDTO>> getUserRentals(
            @AuthenticationPrincipal User user
    ) {
        return ResponseEntity.ok(rentalService.getUserRentals(user.getId()));
    }

    @GetMapping("/owner")
    public ResponseEntity<List<RentalResponseDTO>> getOwnerRentals(
            @AuthenticationPrincipal User user
    ) {
        return ResponseEntity.ok(rentalService.getOwnerRentals(user.getId()));
    }

    @GetMapping("/{rentalId}")
    public ResponseEntity<RentalResponseDTO> getRental(
            @PathVariable Long rentalId,
            @AuthenticationPrincipal User user
    ) {
        return ResponseEntity.ok(rentalService.getRentalById(user.getId(), rentalId));
    }

    @PatchMapping("/{rentalId}/status")
    public ResponseEntity<RentalStatusResponseDTO> updateRentalStatus(
            @PathVariable Long rentalId,
            @RequestBody @Valid RentalStatusUpdateDTO updateDTO,
            @AuthenticationPrincipal User user
    ) {
        return ResponseEntity.ok(rentalService.updateRentalStatus(rentalId, user.getId(), updateDTO));
    }
}