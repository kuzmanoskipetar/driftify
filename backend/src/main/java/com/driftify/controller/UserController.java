package com.driftify.controller;

import com.driftify.exception.handler.ExceptionResponse;
import com.driftify.model.User;
import com.driftify.model.dto.*;
import com.driftify.model.enumeration.SortField;
import com.driftify.service.UserService;
import com.driftify.service.PasswordChangeService;
import com.driftify.service.auth.RefreshTokenCookieFactory;
import com.driftify.util.PageableFactory;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import static com.driftify.config.OpenApiConfig.BEARER_AUTH_SCHEME;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
@Validated
@Tag(
        name = "Users",
        description = "User profile, dashboard, reputation, and owned-listing operations."
)
public class UserController {

    private final UserService userService;
    private final PasswordChangeService passwordChangeService;
    private final RefreshTokenCookieFactory refreshTokenCookieFactory;

    @Operation(
            summary = "Get my profile",
            description = "Returns the complete private profile of the authenticated user."
    )
    @SecurityRequirement(name = BEARER_AUTH_SCHEME)
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Authenticated user's profile retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = UserResponseDTO.class)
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
                    responseCode = "404",
                    description = "Authenticated user was not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @GetMapping("/me")
    public ResponseEntity<UserResponseDTO> getMyProfile(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(userService.getMyProfile(user.getId()));
    }

    @Operation(
            summary = "Update my profile",
            description = """
                    Partially updates the authenticated user's profile. At least one field must
                    be provided. Changing the phone number resets phone verification.
                    """
    )
    @SecurityRequirement(name = BEARER_AUTH_SCHEME)
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Profile updated successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = UserResponseDTO.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Request validation failed or no update fields were provided",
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
                    responseCode = "404",
                    description = "Authenticated user was not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Phone number is already used by another account",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @PatchMapping("/me")
    public ResponseEntity<UserResponseDTO> updateMyProfile(
            @RequestBody @Valid UserUpdateDTO updateDTO,
            @AuthenticationPrincipal User user
    ) {
        return ResponseEntity.ok(userService.updateMyProfile(user.getId(), updateDTO));
    }

    @Operation(
            summary = "Change my password",
            description = """
                    Verifies and replaces the authenticated user's password, revokes every
                    refresh session belonging to the account, and requires a new login.
                    """
    )
    @SecurityRequirement(name = BEARER_AUTH_SCHEME)
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Password changed and active refresh sessions revoked",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Request validation failed or the password change is invalid",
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
            )
    })
    @PatchMapping("/me/password")
    public ResponseEntity<Void> changeMyPassword(
            @RequestBody @Valid PasswordChangeRequest request,
            @AuthenticationPrincipal User user
    ) {
        passwordChangeService.changePassword(user.getId(), request);
        ResponseCookie clearedRefreshTokenCookie = refreshTokenCookieFactory.clear();

        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, clearedRefreshTokenCookie.toString())
                .build();
    }

    @Operation(
            summary = "Get a public user profile",
            description = """
                    Returns a user's public identity and reputation as both car owner and renter.
                    The current API exposes both reputation roles publicly.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Public profile retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = UserPublicResponseDTO.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "User was not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @GetMapping("/{userId}")
    public ResponseEntity<UserPublicResponseDTO> getPublicProfile(
            @Parameter(
                    description = "Identifier of the user",
                    example = "21"
            )
            @PathVariable
            Long userId
    ) {
        return ResponseEntity.ok(userService.getPublicProfile(userId));
    }

    @Operation(
            summary = "Get my dashboard",
            description = """
                    Returns the authenticated user's private profile together with owner and
                    renter activity summaries. Financial totals currently use completed rentals
                    and do not represent settled payment transactions.
                    """
    )
    @SecurityRequirement(name = BEARER_AUTH_SCHEME)
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Dashboard retrieved successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = DashboardResponseDTO.class)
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
                    responseCode = "404",
                    description = "Authenticated user was not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @GetMapping("/me/dashboard")
    public ResponseEntity<DashboardResponseDTO> getDashboard(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(userService.getDashboard(user.getId()));
    }

    @Operation(
            summary = "Get my active car listings",
            description = "Returns active car listings owned by the authenticated user."
    )
    @SecurityRequirement(name = BEARER_AUTH_SCHEME)
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Owned car listings retrieved successfully"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Pagination or sorting parameters are invalid",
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
            )
    })
    @GetMapping("/me/cars")
    public ResponseEntity<Page<CarResponseDTO>> getMyCars(
            @AuthenticationPrincipal User user,

            @Parameter(
                    description = "Zero-based page index",
                    example = "0"
            )
            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Page must be zero or greater")
            int page,

            @Parameter(
                    description = "Number of cars returned per page, from 1 to 100",
                    example = "10"
            )
            @RequestParam(defaultValue = "10")
            @Min(value = 1, message = "Page size must be at least 1")
            @Max(value = 100, message = "Page size must not exceed 100")
            int size,

            @Parameter(
                    description = "Field used to sort the owned listings",
                    example = "created_at",
                    schema = @Schema(
                            allowableValues = {
                                    "created_at",
                                    "first_registration",
                                    "fuel_consumption",
                                    "daily_rate",
                                    "mileage",
                                    "average_rating"
                            }
                    )
            )
            @RequestParam(defaultValue = "created_at")
            SortField sortBy,

            @Parameter(
                    description = "Sort direction",
                    example = "desc",
                    schema = @Schema(
                            allowableValues = {
                                    "asc",
                                    "desc"
                            }
                    )
            )
            @RequestParam(defaultValue = "desc")
            Sort.Direction direction
    ) {
        Pageable pageable = PageableFactory.jpa(page, size, sortBy, direction);

        return ResponseEntity.ok(userService.getMyCars(user.getId(), pageable));
    }
}
