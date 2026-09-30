package com.driftify.controller;

import com.driftify.model.User;
import com.driftify.model.dto.CarRequestDTO;
import com.driftify.model.dto.CarResponseDTO;
import com.driftify.model.dto.CarUpdateDTO;
import com.driftify.model.enumeration.SortField;
import com.driftify.service.CarService;
import com.driftify.util.PageableFactory;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/cars")
@RequiredArgsConstructor
@Validated
public class CarController {

    private final CarService carService;

    @PostMapping
    public ResponseEntity<CarResponseDTO> createCar(
            @RequestBody @Valid CarRequestDTO carRequestDTO,
            @AuthenticationPrincipal User user
    ) {
        CarResponseDTO createdCar = carService.createCar(user.getId(), carRequestDTO);

        URI createdCarLocation = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{carId}")
                .buildAndExpand(createdCar.getId())
                .toUri();

        return ResponseEntity
                .created(createdCarLocation)
                .body(createdCar);
    }

    @DeleteMapping("/{carId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCar(
            @PathVariable Long carId,
            @AuthenticationPrincipal User user
    ) {
        carService.deleteCar(user.getId(), carId);
    }

    @GetMapping
    public ResponseEntity<Page<CarResponseDTO>> getAllCars(
            @RequestParam(name = "page", defaultValue = "0")
            @Min(value = 0, message = "Page must be zero or greater")
            int page,

            @RequestParam(name = "size", defaultValue = "10")
            @Min(value = 1, message = "Page size must be at least 1")
            @Max(value = 100, message = "Page size must not exceed 100")
            int size,

            @RequestParam(name = "sortBy", defaultValue = "created_at") SortField sortBy,
            @RequestParam(name = "direction", defaultValue = "desc") Sort.Direction direction
    ) {
        Pageable pageable = PageableFactory.jpa(page, size, sortBy, direction);

        return ResponseEntity.ok(carService.getAllCars(pageable));
    }

    @GetMapping("/{carId}")
    public ResponseEntity<CarResponseDTO> getCarById(@PathVariable Long carId) {
        return ResponseEntity.ok(carService.getCarById(carId));
    }

    @PatchMapping("/{carId}")
    public ResponseEntity<CarResponseDTO> updateCar(
            @PathVariable Long carId,
            @RequestBody @Valid CarUpdateDTO updateDTO,
            @AuthenticationPrincipal User user
    ) {
        return ResponseEntity.ok(carService.updateCar(carId, user.getId(), updateDTO));
    }
}
