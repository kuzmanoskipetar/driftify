package com.driftify.controller;

import com.driftify.model.User;
import com.driftify.model.dto.RentalRequestDTO;
import com.driftify.model.dto.RentalResponseDTO;
import com.driftify.model.dto.RentalStatusResponseDTO;
import com.driftify.model.dto.RentalStatusUpdateDTO;
import com.driftify.service.RentalService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/rentals")
@RequiredArgsConstructor
@Validated
public class RentalController {
    private final RentalService rentalService;

    @PostMapping
    public ResponseEntity<RentalResponseDTO> createRental(
            @RequestBody @Valid RentalRequestDTO rentalRequestDTO,
            @AuthenticationPrincipal User user
    ) {
        RentalResponseDTO createdRental = rentalService.createRental(user.getId(), rentalRequestDTO);

        URI createdRentalLocation = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{rentalId}")
                .buildAndExpand(createdRental.getId())
                .toUri();

        return ResponseEntity
                .created(createdRentalLocation)
                .body(createdRental);
    }

    @GetMapping("/user")
    public ResponseEntity<Page<RentalResponseDTO>> getUserRentals(
            @AuthenticationPrincipal User user,

            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Page must be zero or greater")
            int page,

            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "Page size must be at least 1")
            @Max(value = 100, message = "Page size must not exceed 100")
            int size
    ) {
        return ResponseEntity.ok(rentalService.getUserRentals(user.getId(), page, size));
    }

    @GetMapping("/owner")
    public ResponseEntity<Page<RentalResponseDTO>> getOwnerRentals(
            @AuthenticationPrincipal User user,

            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Page must be zero or greater")
            int page,

            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "Page size must be at least 1")
            @Max(value = 100, message = "Page size must not exceed 100")
            int size
    ) {
        return ResponseEntity.ok(rentalService.getOwnerRentals(user.getId(), page, size));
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