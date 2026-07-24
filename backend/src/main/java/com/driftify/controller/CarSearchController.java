package com.driftify.controller;

import com.driftify.model.dto.CarResponseDTO;
import com.driftify.model.dto.CarSearchRequestDTO;
import com.driftify.model.enumeration.SortField;
import com.driftify.service.CarSearchService;
import com.driftify.util.PageableFactory;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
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
            @RequestParam(name = "sortBy", defaultValue = "average_rating") SortField sortBy,
            @RequestParam(name = "direction", defaultValue = "desc") Sort.Direction direction
    ) {
        Pageable pageable = PageableFactory.sql(page, size, sortBy, direction);

        return ResponseEntity.ok(carSearchService.searchCars(searchRequest, pageable));
    }
}
