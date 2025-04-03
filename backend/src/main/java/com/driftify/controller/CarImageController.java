package com.driftify.controller;

import com.driftify.model.CarImage;
import com.driftify.model.User;
import com.driftify.model.dto.CarImageResponseDTO;
import com.driftify.model.dto.CarImageUploadResponseDTO;
import com.driftify.service.CarImageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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

    @GetMapping(value = "/{imageId}", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    public ResponseEntity<byte[]> getImage(
            @PathVariable Long carId,
            @PathVariable Long imageId
    ) {
        CarImage image = carImageService.getImage(carId, imageId);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.getContentType()))
                .body(image.getData());
    }

    @GetMapping
    public ResponseEntity<List<CarImageResponseDTO>> getImages(
            @PathVariable Long carId
    ) {
        List<CarImageResponseDTO> images = carImageService.getCarImages(carId);
        return ResponseEntity.ok(images);
    }

    @PatchMapping("/primary/{imageId}")
    public ResponseEntity<Void> setPrimaryImage(
            @PathVariable Long carId,
            @PathVariable Long imageId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        Long userId = ((User) userDetails).getId();
        carImageService.setPrimaryImage(carId, imageId, userId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{imageId}")
    public ResponseEntity<Void> deleteImage(
            @PathVariable Long carId,
            @PathVariable Long imageId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        Long userId = ((User) userDetails).getId();
        carImageService.deleteImage(carId, imageId, userId);
        return ResponseEntity.noContent().build();
    }
}
