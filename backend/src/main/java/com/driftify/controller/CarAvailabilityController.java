package com.driftify.controller;

import com.driftify.model.User;

import com.driftify.model.dto.CarAvailabilityRequestDTO;
import com.driftify.model.dto.CarAvailabilityResponseDTO;
import com.driftify.service.CarAvailabilityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/cars/{carId}/availability")
@RequiredArgsConstructor
@Validated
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
}
