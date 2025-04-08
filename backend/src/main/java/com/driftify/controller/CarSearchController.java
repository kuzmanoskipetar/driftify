package com.driftify.controller;

import com.driftify.exception.InvalidDateRangeException;
import com.driftify.exception.InvalidPriceRangeException;
import com.driftify.exception.InvalidSortDirectionException;
import com.driftify.model.dto.CarResponseDTO;
import com.driftify.model.dto.CarSearchRequestDTO;
import com.driftify.model.enumeration.SortField;
import com.driftify.service.CarSearchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/cars/search")
@RequiredArgsConstructor
public class CarSearchController {
    private final CarSearchService carSearchService;

    @GetMapping
    public ResponseEntity<Page<CarResponseDTO>> searchCars(
            @Valid @ModelAttribute CarSearchRequestDTO searchRequest,
            @RequestParam(name = "page", defaultValue = "0", required = false) int page,
            @RequestParam(name = "size", defaultValue = "10", required = false) int size,
            @RequestParam(name = "sortBy", defaultValue = "AVERAGE_RATING", required = false) String sortBy,
            @RequestParam(name = "direction", defaultValue = "desc", required = false) String direction
    ) {
        if (searchRequest.getStartDate() != null && searchRequest.getEndDate() != null
                && searchRequest.getStartDate().isAfter(searchRequest.getEndDate())) {
            throw new InvalidDateRangeException("Start date cannot be after end date");
        }

        if (searchRequest.getMinPrice() != null && searchRequest.getMaxPrice() != null
                && searchRequest.getMinPrice().compareTo(searchRequest.getMaxPrice()) > 0) {
            throw new InvalidPriceRangeException("Minimum price cannot be greater than maximum price");
        }

        Sort.Direction sortDirection;
        try {
            sortDirection = Sort.Direction.fromString(direction.toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new InvalidSortDirectionException("Direction must be either 'ASC' or 'DESC'");
        }

        SortField sortField = SortField.fromString(sortBy);
        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(sortDirection, sortField.getSqlName())
        );

        Page<CarResponseDTO> results = carSearchService.searchCars(searchRequest, pageable);

        return ResponseEntity.ok(results);
    }
}
