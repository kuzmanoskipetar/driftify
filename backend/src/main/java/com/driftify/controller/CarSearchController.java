package com.driftify.controller;

import com.driftify.model.dto.CarResponseDTO;
import com.driftify.model.dto.CarSearchRequestDTO;
import com.driftify.service.CarSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/cars/search")
@RequiredArgsConstructor
public class CarSearchController {
    private final CarSearchService carSearchService;

    @GetMapping
    public ResponseEntity<Page<CarResponseDTO>> searchCars(
            @ModelAttribute CarSearchRequestDTO searchRequest
    ) {
        Page<CarResponseDTO> results = carSearchService.searchCars(searchRequest);
        return ResponseEntity.ok(results);
    }
}
