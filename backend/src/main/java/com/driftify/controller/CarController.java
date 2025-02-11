package com.driftify.controller;

import com.driftify.exception.InvalidSortDirectionException;
import com.driftify.model.User;
import com.driftify.model.dto.CarRequestDTO;
import com.driftify.model.dto.CarResponseDTO;
import com.driftify.model.dto.CarUpdateDTO;
import com.driftify.model.enumeration.SortField;
import com.driftify.service.CarService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/cars")
@RequiredArgsConstructor
@Validated
public class CarController {

    private final CarService carService;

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

    @GetMapping
    public ResponseEntity<Page<CarResponseDTO>> getAllCars(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "sortBy", defaultValue = "createdAt") String sortBy,
            @RequestParam(name = "direction", defaultValue = "desc") String direction
    ) {

        Sort.Direction sortDirection;
        try {
            sortDirection = Sort.Direction.fromString(direction.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidSortDirectionException("Direction must be either 'ASC' or 'DESC'");
        }

        SortField sortField = SortField.fromString(sortBy);
        Pageable pageable = PageRequest.of(page, size,
                Sort.by(sortDirection, sortField.getFieldName()));

        return ResponseEntity.ok(carService.getAllCars(pageable));
    }

    @GetMapping("/{carId}")
    public ResponseEntity<CarResponseDTO> getCarById(@PathVariable Long carId) {
        return ResponseEntity.ok(carService.getCarById(carId));
    }

    @PutMapping("/{carId}")
    public ResponseEntity<CarResponseDTO> updateCar(
            @PathVariable Long carId,
            @RequestBody @Valid CarUpdateDTO updateDTO,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        Long userId = ((User) userDetails).getId();
        return ResponseEntity.ok(carService.updateCar(carId, userId, updateDTO));
    }
}
