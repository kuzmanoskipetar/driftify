package com.driftify.controller;

import com.driftify.model.User;
import com.driftify.model.dto.CarRequestDTO;
import com.driftify.model.dto.CarResponseDTO;
import com.driftify.service.imple.CarServiceImpl;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/cars")
@RequiredArgsConstructor
public class CarController {

    private final CarServiceImpl carService;

    @PostMapping
    public ResponseEntity<CarResponseDTO> createCar(
            @RequestParam(name = "ownerId") Long ownerId,
            @RequestBody @Valid CarRequestDTO carRequestDTO
    ) {
        CarResponseDTO car = carService.createCar(ownerId, carRequestDTO);
        return new ResponseEntity<>(car, HttpStatus.CREATED);
    }

    @DeleteMapping("/{carId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCar(
            @PathVariable Long carId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        Long userId = ((User) userDetails).getId();
        carService.deleteCar(userId, carId);
    }
}
