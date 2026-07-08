package com.driftify.controller;

import com.driftify.model.User;
import com.driftify.model.dto.CarAvailabilityRequestDTO;
import com.driftify.model.dto.CarAvailabilityResponseDTO;
import com.driftify.service.CarAvailabilityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/cars/{carId}/availability")
@RequiredArgsConstructor
public class CarAvailabilityController {

    private final CarAvailabilityService availabilityService;

    @PostMapping("/block")
    public ResponseEntity<List<CarAvailabilityResponseDTO>> blockDates(
            @PathVariable Long carId,
            @RequestBody @Valid CarAvailabilityRequestDTO requestDTO,
            @AuthenticationPrincipal User user
    ) {
        return ResponseEntity.ok(availabilityService.blockCarDates(carId, user.getId(), requestDTO));
    }

    @DeleteMapping("/unblock")
    public ResponseEntity<Void> unblockDates(
            @PathVariable Long carId,
            @RequestParam(name = "startDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(name = "endDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @AuthenticationPrincipal User user
    ) {
        availabilityService.unblockCarDates(carId, user.getId(), startDate, endDate);
        return ResponseEntity.noContent().build();
    }
}
