package com.driftify.controller;

import com.driftify.model.User;
import com.driftify.model.dto.CarImageUploadResponseDTO;
import com.driftify.service.CarImageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/cars/{carId}/images")
@RequiredArgsConstructor
public class CarImageController {
    private final CarImageService carImageService;

    @PostMapping
    public ResponseEntity<CarImageUploadResponseDTO> uploadImages(
            @PathVariable Long carId,
            @RequestParam("files") List<MultipartFile> files,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        Long userId = ((User) userDetails).getId();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(carImageService.uploadImages(carId, userId, files));
    }
}
