package com.driftify.auth.controller;

import com.driftify.exception.handler.ExceptionResponse;
import com.driftify.auth.dto.AuthenticationRequest;
import com.driftify.auth.dto.AuthenticationResponse;
import com.driftify.auth.email.dto.EmailVerificationRequest;
import com.driftify.auth.email.dto.EmailVerificationResendRequest;
import com.driftify.auth.passwordreset.dto.PasswordResetConfirmRequest;
import com.driftify.auth.passwordreset.dto.PasswordResetRequest;
import com.driftify.auth.dto.RegistrationRequest;
import com.driftify.auth.service.AuthService;
import com.driftify.auth.email.service.EmailVerificationService;
import com.driftify.auth.passwordreset.service.PasswordResetService;
import com.driftify.auth.refreshtoken.service.RefreshTokenService;
import com.driftify.auth.service.AuthenticatedSession;
import com.driftify.auth.refreshtoken.service.RefreshTokenCookieFactory;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Tag(
        name = "Authentication",
        description = "User registration and authentication operations."
)
public class AuthenticationController {

    private final AuthService authService;
    private final RefreshTokenService refreshTokenService;
    private final RefreshTokenCookieFactory refreshTokenCookieFactory;
    private final EmailVerificationService emailVerificationService;
    private final PasswordResetService passwordResetService;

    @Operation(
            summary = "Register a user",
            description = "Creates a new user account and returns the URI of the created public profile."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "User registered successfully",
                    headers = @Header(
                            name = "Location",
                            description = "URI of the created user's public profile"
                    ),
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Request validation failed",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Username or email is already in use",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @PostMapping("/register")
    public ResponseEntity<Void> register(@RequestBody @Valid RegistrationRequest request) {
        Long createdUserId = authService.register(request);

        URI createdUserLocation = ServletUriComponentsBuilder
                .fromCurrentContextPath()
                .path("/users/{userId}")
                .buildAndExpand(createdUserId)
                .toUri();

        return ResponseEntity
                .created(createdUserLocation)
                .build();
    }

    @Operation(
            summary = "Verify an email address",
            description = "Consumes a valid email-verification token and marks the account's email address as verified."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Email address verified successfully",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Verification token is missing, invalid, expired, invalidated, or already used",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @PostMapping("/email-verification/confirm")
    public ResponseEntity<Void> verifyEmail(@RequestBody @Valid EmailVerificationRequest request) {
        emailVerificationService.verify(request.getToken());

        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }

    @Operation(
            summary = "Resend an email-verification link",
            description = "Requests a new verification link without revealing whether the email belongs to an eligible account."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Request accepted regardless of whether an eligible account exists",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Email is missing or malformed",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @PostMapping("/email-verification/resend")
    public ResponseEntity<Void> resendEmailVerification(@RequestBody @Valid EmailVerificationResendRequest request) {
        emailVerificationService.resend(request.getEmail());

        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }

    @Operation(
            summary = "Request a password reset",
            description = "Requests a password-reset link without revealing whether the email belongs to an eligible account."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Request accepted regardless of whether an eligible account exists",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Email is missing or malformed",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @PostMapping("/password-reset/request")
    public ResponseEntity<Void> requestPasswordReset(@RequestBody @Valid PasswordResetRequest request) {
        passwordResetService.requestReset(request.getEmail());

        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }

    @Operation(
            summary = "Reset a forgotten password",
            description = "Consumes a valid password-reset token, replaces the password, and revokes active sessions."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Password reset successfully",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Request validation failed or the password-reset token is invalid, expired, invalidated, or already used",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @PostMapping("/password-reset/confirm")
    public ResponseEntity<Void> confirmPasswordReset(@RequestBody @Valid PasswordResetConfirmRequest request) {
        passwordResetService.resetPassword(request);

        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }

    @Operation(
            summary = "Authenticate a user",
            description = "Validates user credentials and returns a JWT access token."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Authentication successful",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = AuthenticationResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Request validation failed",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Credentials are invalid or the account cannot authenticate",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "429",
                    description = "Too many login requests were sent from the client address",
                    headers = @Header(
                            name = "Retry-After",
                            description = "Seconds until this client address may attempt authentication again"
                    ),
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @PostMapping("/authenticate")
    public ResponseEntity<AuthenticationResponse> authenticate(@RequestBody @Valid AuthenticationRequest request) {
        AuthenticatedSession authenticatedSession = authService.authenticate(request);
        ResponseCookie refreshTokenCookie = refreshTokenCookieFactory.create(authenticatedSession.refreshToken());

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.toString())
                .body(authenticatedSession.response());
    }

    @Operation(
            summary = "Refresh an authenticated session",
            description = "Rotates a valid refresh token and returns a new JWT access token."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Session refreshed successfully",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = AuthenticationResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Refresh token is missing, invalid, expired, revoked, or reused",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @PostMapping("/refresh")
    public ResponseEntity<AuthenticationResponse> refresh(
            @CookieValue(
                    name = "${application.security.refresh-token.cookie.name}",
                    required = false
            )
            String rawRefreshToken
    ) {
        AuthenticatedSession authenticatedSession = refreshTokenService.refresh(rawRefreshToken);
        ResponseCookie refreshTokenCookie = refreshTokenCookieFactory.create(authenticatedSession.refreshToken());

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.toString())
                .body(authenticatedSession.response());
    }

    @Operation(
            summary = "Log out the current session",
            description = "Revokes the current refresh-token family and removes its browser cookie."
    )
    @ApiResponse(
            responseCode = "204",
            description = "Session logged out or already inactive",
            content = @Content
    )
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(
                    name = "${application.security.refresh-token.cookie.name}",
                    required = false
            )
            String rawRefreshToken
    ) {
        refreshTokenService.logout(rawRefreshToken);
        ResponseCookie clearedRefreshTokenCookie = refreshTokenCookieFactory.clear();

        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, clearedRefreshTokenCookie.toString())
                .build();
    }
}
