package com.driftify.controller;

import com.driftify.exception.InvalidSortDirectionException;
import com.driftify.model.dto.CarResponseDTO;
import com.driftify.model.dto.CarSearchRequestDTO;
import com.driftify.model.enumeration.SortField;
import com.driftify.service.CarSearchService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/cars/search")
@RequiredArgsConstructor
@Validated
public class CarSearchController {
    private final CarSearchService carSearchService;

    @GetMapping
    public ResponseEntity<Page<CarResponseDTO>> searchCars(
            @Valid @ModelAttribute CarSearchRequestDTO searchRequest,
            @Min(0) @RequestParam(name = "page", defaultValue = "0") int page,
            @Min(1) @Max(100) @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "sortBy", defaultValue = "AVERAGE_RATING") String sortBy,
            @RequestParam(name = "direction", defaultValue = "desc") String direction
    ) {

        Pageable pageable = PageRequest.of(page, size, buildSort(sortBy, direction));

        return ResponseEntity.ok(carSearchService.searchCars(searchRequest, pageable));
    }

    private Sort buildSort(String sortBy, String direction) {

        Sort.Direction directionEnum;

        try {
            directionEnum = Sort.Direction.fromString(direction);
        } catch (IllegalArgumentException ex) {
            throw new InvalidSortDirectionException("Direction must be ASC or DESC");
        }

        return Sort.by(directionEnum, SortField.fromString(sortBy).getSqlName());
    }
}
