package com.driftify.controller;

import com.driftify.model.User;
import com.driftify.model.dto.CarAvailabilityRequestDTO;
import com.driftify.model.dto.CarAvailabilityResponseDTO;
import com.driftify.service.CarAvailabilityService;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/cars/{carId}/availability")
@RequiredArgsConstructor
@Validated
@Transactional
public class CarAvailabilityController {

    private final CarAvailabilityService availabilityService;

    @PostMapping("/block")
    public ResponseEntity<List<CarAvailabilityResponseDTO>> blockDates(
            @PathVariable Long carId,
            @RequestBody @Valid CarAvailabilityRequestDTO requestDTO,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        Long userId = ((User) userDetails).getId();
        return ResponseEntity.ok(availabilityService.blockCarDates(carId, userId, requestDTO));
    }

    @DeleteMapping("/unblock")
    public ResponseEntity<Void> unblockDates(
            @PathVariable Long carId,
            @RequestParam(name = "startDate") @DateTimeFormat LocalDate startDate,
            @RequestParam(name = "endDate") @DateTimeFormat LocalDate endDate,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        Long userId = ((User) userDetails).getId();
        availabilityService.unblockCarDates(carId, userId, startDate, endDate);

        return ResponseEntity.noContent()
                .build();
    }
}
