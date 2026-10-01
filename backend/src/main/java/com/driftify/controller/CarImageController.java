package com.driftify.controller;

import com.driftify.exception.handler.ExceptionResponse;
import com.driftify.model.CarImage;
import com.driftify.model.User;
import com.driftify.model.dto.CarImageResponseDTO;
import com.driftify.model.dto.CarImageUploadResponseDTO;
import com.driftify.service.CarImageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

import static com.driftify.config.OpenApiConfig.BEARER_AUTH_SCHEME;

@RestController
@RequestMapping("/cars/{carId}/images")
@RequiredArgsConstructor
@Tag(
        name = "Car Images",
        description = "Car image upload, retrieval, primary-image, and deletion operations."
)
public class CarImageController {
    private final CarImageService carImageService;

    @Operation(
            summary = "Upload car images",
            description = """
                    Uploads one or more images for a car owned by the authenticated user.
                    A car may have at most 16 images and each file may be at most 10 MB.
                    The first successfully uploaded image becomes the primary image automatically.
                    Individual invalid files are reported in the response while valid files are retained.
                    """
    )
    @SecurityRequirement(name = BEARER_AUTH_SCHEME)
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Upload request processed successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = CarImageUploadResponseDTO.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "No files were provided or the maximum image count would be exceeded",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Authentication is required",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "The authenticated user does not own the car",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Active car listing was not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Concurrent image changes conflict with the car's primary-image state",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @PostMapping
    public ResponseEntity<CarImageUploadResponseDTO> uploadImages(
            @Parameter(
                    description = "Identifier of the car receiving the images",
                    example = "42"
            )
            @PathVariable
            Long carId,

            @Parameter(
                    description = """
                            Image files in JPEG, PNG, GIF, WebP, BMP, or TIFF format.
                            Each file may be at most 10 MB.
                            """,
                    required = true
            )
            @RequestParam("files")
            List<MultipartFile> files,

            @AuthenticationPrincipal
            User user
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(carImageService.uploadImages(carId, user.getId(), files));
    }

    @Operation(
            summary = "Download a car image",
            description = "Returns the binary content of one image belonging to an active car listing."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Image retrieved successfully",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_OCTET_STREAM_VALUE,
                            schema = @Schema(
                                    type = "string",
                                    format = "binary"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "The car or requested image was not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @GetMapping(value = "/{imageId}", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    public ResponseEntity<byte[]> getImage(
            @Parameter(
                    description = "Identifier of the car that owns the image",
                    example = "42"
            )
            @PathVariable
            Long carId,

            @Parameter(
                    description = "Identifier of the image",
                    example = "15"
            )
            @PathVariable
            Long imageId
    ) {
        CarImage image = carImageService.getImage(carId, imageId);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.getContentType()))
                .body(image.getData());
    }

    @Operation(
            summary = "Get car image metadata",
            description = """
                    Returns metadata for all images belonging to an active car listing.
                    The primary image is returned first, followed by the remaining images in ID order.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Image metadata retrieved successfully"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Active car listing was not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @GetMapping
    public ResponseEntity<List<CarImageResponseDTO>> getImages(
            @Parameter(
                    description = "Identifier of the car whose image metadata will be returned",
                    example = "42"
            )
            @PathVariable
            Long carId
    ) {
        return ResponseEntity.ok(carImageService.getCarImages(carId));
    }

    @Operation(
            summary = "Set the primary car image",
            description = """
                    Makes the selected image the primary image for a car owned by the
                    authenticated user. The existing primary image is demoted automatically.
                    """
    )
    @SecurityRequirement(name = BEARER_AUTH_SCHEME)
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Primary image updated successfully"
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Authentication is required",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "The authenticated user does not own the car",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "The car or requested image was not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Concurrent image changes conflict with the car's primary-image state",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @PatchMapping("/primary/{imageId}")
    public ResponseEntity<Void> setPrimaryImage(
            @Parameter(
                    description = "Identifier of the car",
                    example = "42"
            )
            @PathVariable
            Long carId,

            @Parameter(
                    description = "Identifier of the image that should become primary",
                    example = "15"
            )
            @PathVariable
            Long imageId,

            @AuthenticationPrincipal
            User user
    ) {
        carImageService.setPrimaryImage(carId, imageId, user.getId());
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Delete a car image",
            description = """
                    Deletes an image from a car owned by the authenticated user.
                    If the primary image is deleted, another existing image is promoted automatically.
                    A car is allowed to have no images.
                    """
    )
    @SecurityRequirement(name = BEARER_AUTH_SCHEME)
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Image deleted successfully"
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Authentication is required",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "The authenticated user does not own the car",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "The car or requested image was not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @DeleteMapping("/{imageId}")
    public ResponseEntity<Void> deleteImage(
            @Parameter(
                    description = "Identifier of the car",
                    example = "42"
            )
            @PathVariable
            Long carId,

            @Parameter(
                    description = "Identifier of the image to delete",
                    example = "15"
            )
            @PathVariable
            Long imageId,

            @AuthenticationPrincipal
            User user
    ) {
        carImageService.deleteImage(carId, imageId, user.getId());
        return ResponseEntity.noContent().build();
    }
}
