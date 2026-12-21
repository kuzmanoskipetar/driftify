package com.driftify.auth.controller;

import com.driftify.auth.security.filter.JwtFilter;
import com.driftify.auth.login.ratelimit.LoginRateLimitInterceptor;
import com.driftify.auth.login.ratelimit.LoginRateLimitWebConfig;
import com.driftify.auth.email.exception.InvalidEmailVerificationTokenException;
import com.driftify.auth.passwordreset.exception.InvalidPasswordResetTokenException;
import com.driftify.auth.dto.AuthenticationRequest;
import com.driftify.auth.dto.AuthenticationResponse;
import com.driftify.auth.passwordreset.dto.PasswordResetConfirmRequest;
import com.driftify.auth.dto.RegistrationRequest;
import com.driftify.auth.service.AuthService;
import com.driftify.auth.email.service.EmailVerificationService;
import com.driftify.auth.passwordreset.service.PasswordResetService;
import com.driftify.auth.refreshtoken.service.RefreshTokenService;
import com.driftify.auth.service.AuthenticatedSession;
import com.driftify.auth.refreshtoken.service.IssuedRefreshToken;
import com.driftify.auth.login.ratelimit.LoginRateLimitDecision;
import com.driftify.auth.login.ratelimit.LoginRateLimiter;
import com.driftify.auth.refreshtoken.service.RefreshTokenCookieFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.hamcrest.Matchers.hasItems;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
        controllers = AuthenticationController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = JwtFilter.class
        )
)
@AutoConfigureMockMvc(addFilters = false)
@Import({
        LoginRateLimitInterceptor.class,
        LoginRateLimitWebConfig.class
})
class AuthenticationControllerTest {

    private static final Long USER_ID = 2L;
    private static final String ACCESS_TOKEN = "generated.jwt.token";
    private static final String RAW_REFRESH_TOKEN = "raw-refresh-token";
    private static final String RAW_EMAIL_VERIFICATION_TOKEN = "raw-email-verification-token";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private RefreshTokenService refreshTokenService;

    @MockitoBean
    private RefreshTokenCookieFactory refreshTokenCookieFactory;

    @MockitoBean
    private EmailVerificationService emailVerificationService;

    @MockitoBean
    private PasswordResetService passwordResetService;

    @MockitoBean
    private LoginRateLimiter loginRateLimiter;

    @BeforeEach
    void setUp() {
        when(loginRateLimiter.checkRequest(anyString()))
                .thenReturn(LoginRateLimitDecision.permitted());
    }

    @Test
    void shouldRegisterUserAndReturnCreatedResourceLocation() throws Exception {
        when(authService.register(any(RegistrationRequest.class)))
                .thenReturn(USER_ID);

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "drift_user",
                                  "firstName": "Driftify",
                                  "lastName": "User",
                                  "password": "StrongPassword1!",
                                  "email": "driftify@example.com",
                                  "phoneNumber": "+38970123456"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string(
                        "Location",
                        "http://localhost/users/2"
                ))
                .andExpect(content().string(""));

        ArgumentCaptor<RegistrationRequest> requestCaptor = ArgumentCaptor.forClass(RegistrationRequest.class);

        verify(authService).register(requestCaptor.capture());

        RegistrationRequest capturedRequest = requestCaptor.getValue();

        assertAll(
                () -> assertEquals(
                        "drift_user",
                        capturedRequest.getUsername()
                ),
                () -> assertEquals(
                        "Driftify",
                        capturedRequest.getFirstName()
                ),
                () -> assertEquals(
                        "User",
                        capturedRequest.getLastName()
                ),
                () -> assertEquals(
                        "StrongPassword1!",
                        capturedRequest.getPassword()
                ),
                () -> assertEquals(
                        "driftify@example.com",
                        capturedRequest.getEmail()
                ),
                () -> assertEquals(
                        "+38970123456",
                        capturedRequest.getPhoneNumber()
                )
        );
    }

    @Test
    void shouldRegisterUserWithoutPhoneNumber() throws Exception {
        when(authService.register(any(RegistrationRequest.class)))
                .thenReturn(USER_ID);

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "drift_user",
                                  "firstName": "Driftify",
                                  "lastName": "User",
                                  "password": "StrongPassword1!",
                                  "email": "driftify@example.com"
                                }
                                """))
                .andExpect(status().isCreated());

        ArgumentCaptor<RegistrationRequest> requestCaptor = ArgumentCaptor.forClass(RegistrationRequest.class);

        verify(authService).register(requestCaptor.capture());

        assertNull(requestCaptor.getValue().getPhoneNumber());
    }

    @Test
    void shouldVerifyEmailAndDisableResponseCaching() throws Exception {
        mockMvc.perform(post("/auth/email-verification/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": "raw-email-verification-token"
                                }
                                """))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(content().string(""));

        verify(emailVerificationService).verify(RAW_EMAIL_VERIFICATION_TOKEN);
    }

    @Test
    void shouldRejectMissingEmailVerificationToken() throws Exception {
        mockMvc.perform(post("/auth/email-verification/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": " "
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors").value(
                        hasItems("token: Verification token is required")
                ));

        verifyNoInteractions(emailVerificationService);
    }

    @Test
    void shouldReturnGenericErrorForInvalidEmailVerificationToken() throws Exception {
        doThrow(new InvalidEmailVerificationTokenException(
                "Internal token state must not be exposed"
        )).when(emailVerificationService).verify(RAW_EMAIL_VERIFICATION_TOKEN);

        mockMvc.perform(post("/auth/email-verification/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": "raw-email-verification-token"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.businessErrorCode").value(341))
                .andExpect(jsonPath("$.businessErrorDescription").value(
                        "Invalid or expired email verification token"
                ))
                .andExpect(jsonPath("$.error").value(
                        "Invalid or expired email verification token"
                ));
    }

    @Test
    void shouldAcceptEmailVerificationResendWithoutExposingAccountState() throws Exception {
        mockMvc.perform(post("/auth/email-verification/resend")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "drift.user@example.com"
                                }
                                """))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(content().string(""));

        verify(emailVerificationService).resend("drift.user@example.com");
    }

    @Test
    void shouldRejectMalformedEmailVerificationResendAddress() throws Exception {
        mockMvc.perform(post("/auth/email-verification/resend")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "not-an-email"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors").value(
                        hasItems("email: Email is invalid")
                ));

        verifyNoInteractions(emailVerificationService);
    }

    @Test
    void shouldAcceptPasswordResetRequestWithoutExposingAccountState() throws Exception {
        mockMvc.perform(post("/auth/password-reset/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "drift.user@example.com"
                                }
                                """))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(content().string(""));

        verify(passwordResetService).requestReset("drift.user@example.com");
    }

    @Test
    void shouldRejectMalformedPasswordResetAddress() throws Exception {
        mockMvc.perform(post("/auth/password-reset/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "not-an-email"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors").value(
                        hasItems("email: Email is invalid")
                ));

        verifyNoInteractions(passwordResetService);
    }

    @Test
    void shouldConfirmPasswordResetAndDisableResponseCaching() throws Exception {
        mockMvc.perform(post("/auth/password-reset/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": "raw-password-reset-token",
                                  "newPassword": "NewPassword1!",
                                  "confirmNewPassword": "NewPassword1!"
                                }
                                """))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(content().string(""));

        ArgumentCaptor<PasswordResetConfirmRequest> requestCaptor =
                ArgumentCaptor.forClass(PasswordResetConfirmRequest.class);

        verify(passwordResetService).resetPassword(requestCaptor.capture());

        PasswordResetConfirmRequest capturedRequest = requestCaptor.getValue();

        assertAll(
                () -> assertEquals("raw-password-reset-token", capturedRequest.getToken()),
                () -> assertEquals("NewPassword1!", capturedRequest.getNewPassword()),
                () -> assertEquals("NewPassword1!", capturedRequest.getConfirmNewPassword())
        );
    }

    @Test
    void shouldReturnGenericErrorForInvalidPasswordResetToken() throws Exception {
        doThrow(new InvalidPasswordResetTokenException(
                "Internal token state must not be exposed"
        )).when(passwordResetService).resetPassword(any(PasswordResetConfirmRequest.class));

        mockMvc.perform(post("/auth/password-reset/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": "raw-password-reset-token",
                                  "newPassword": "NewPassword1!",
                                  "confirmNewPassword": "NewPassword1!"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.businessErrorCode").value(343))
                .andExpect(jsonPath("$.businessErrorDescription").value(
                        "Invalid or expired password reset token"
                ))
                .andExpect(jsonPath("$.error").value(
                        "Invalid or expired password reset token"
                ));
    }

    @Test
    void shouldRejectRegistrationWithMissingRequiredFields() throws Exception {
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(330))
                .andExpect(jsonPath("$.businessErrorDescription").value("Validation failed"))
                .andExpect(jsonPath("$.validationErrors", hasItems(
                        "username: Username is required",
                        "firstName: First name is required",
                        "lastName: Last name is required",
                        "password: Password is required",
                        "email: Email is required"
                )));

        verifyNoInteractions(authService);
    }

    @Test
    void shouldAuthenticateUserAndReturnAccessToken() throws Exception {
        AuthenticationResponse response = AuthenticationResponse.builder()
                .token(ACCESS_TOKEN)
                .build();

        IssuedRefreshToken refreshToken = new IssuedRefreshToken(
                RAW_REFRESH_TOKEN,
                LocalDateTime.of(2027, 1, 1, 12, 0)
        );

        AuthenticatedSession authenticatedSession = new AuthenticatedSession(
                response,
                refreshToken
        );

        ResponseCookie refreshTokenCookie = ResponseCookie.from(
                        "driftify_refresh_token",
                        RAW_REFRESH_TOKEN
                )
                .httpOnly(true)
                .path("/api/v1/auth")
                .build();

        when(authService.authenticate(any(AuthenticationRequest.class)))
                .thenReturn(authenticatedSession);

        when(refreshTokenCookieFactory.create(refreshToken))
                .thenReturn(refreshTokenCookie);

        mockMvc.perform(post("/auth/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "drift_user",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.token").value(ACCESS_TOKEN))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(header().string(
                        "Set-Cookie",
                        refreshTokenCookie.toString()
                ));

        ArgumentCaptor<AuthenticationRequest> requestCaptor = ArgumentCaptor.forClass(AuthenticationRequest.class);

        verify(authService).authenticate(requestCaptor.capture());
        verify(refreshTokenCookieFactory).create(refreshToken);

        AuthenticationRequest capturedRequest = requestCaptor.getValue();

        assertAll(
                () -> assertEquals(
                        "drift_user",
                        capturedRequest.getUsername()
                ),
                () -> assertEquals(
                        "password123",
                        capturedRequest.getPassword()
                )
        );
    }

    @Test
    void shouldRejectAuthenticationWhenClientExceedsRateLimit() throws Exception {
        when(loginRateLimiter.checkRequest(anyString()))
                .thenReturn(LoginRateLimitDecision.rejected(42));

        mockMvc.perform(post("/auth/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "drift_user",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "42"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(340))
                .andExpect(jsonPath("$.businessErrorDescription").value(
                        "Too many login requests"
                ))
                .andExpect(jsonPath("$.error").value(
                        "Too many login requests"
                ));

        verify(loginRateLimiter).checkRequest(anyString());
        verifyNoInteractions(authService);
    }

    @Test
    void shouldRejectAuthenticationWithMissingCredentials() throws Exception {
        mockMvc.perform(post("/auth/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(330))
                .andExpect(jsonPath("$.businessErrorDescription").value("Validation failed"))
                .andExpect(jsonPath("$.validationErrors", hasItems(
                        "username: Username is required",
                        "password: Password is required"
                )));

        verifyNoInteractions(authService);
    }

    @Test
    void shouldRefreshSessionAndReplaceRefreshTokenCookie() throws Exception {
        AuthenticationResponse response = AuthenticationResponse.builder()
                .token("refreshed.jwt.token")
                .build();

        IssuedRefreshToken replacementRefreshToken = new IssuedRefreshToken(
                "replacement-refresh-token",
                LocalDateTime.of(2027, 1, 1, 12, 0)
        );

        AuthenticatedSession authenticatedSession = new AuthenticatedSession(
                response,
                replacementRefreshToken
        );

        ResponseCookie replacementCookie = ResponseCookie.from(
                        "driftify_refresh_token",
                        replacementRefreshToken.value()
                )
                .httpOnly(true)
                .path("/api/v1/auth")
                .build();

        when(refreshTokenService.refresh(RAW_REFRESH_TOKEN))
                .thenReturn(authenticatedSession);

        when(refreshTokenCookieFactory.create(replacementRefreshToken))
                .thenReturn(replacementCookie);

        mockMvc.perform(post("/auth/refresh")
                        .cookie(new jakarta.servlet.http.Cookie(
                                "driftify_refresh_token",
                                RAW_REFRESH_TOKEN
                        )))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.token").value("refreshed.jwt.token"))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(header().string(
                        HttpHeaders.SET_COOKIE,
                        replacementCookie.toString()
                ));

        verify(refreshTokenService).refresh(RAW_REFRESH_TOKEN);
        verify(refreshTokenCookieFactory).create(replacementRefreshToken);
    }

    @Test
    void shouldPassMissingRefreshTokenCookieToServiceForSafeRejection() throws Exception {
        when(refreshTokenService.refresh(null))
                .thenThrow(new com.driftify.auth.refreshtoken.exception.InvalidRefreshTokenException(
                        "Refresh token is required"
                ));

        mockMvc.perform(post("/auth/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(339))
                .andExpect(jsonPath("$.businessErrorDescription").value(
                        "Invalid or expired refresh token"
                ))
                .andExpect(jsonPath("$.error").value(
                        "Invalid or expired refresh token"
                ));

        verify(refreshTokenService).refresh(null);
        verifyNoInteractions(refreshTokenCookieFactory);
    }

    @Test
    void shouldLogoutCurrentSessionAndClearRefreshTokenCookie() throws Exception {
        ResponseCookie clearedCookie = ResponseCookie.from(
                        "driftify_refresh_token",
                        ""
                )
                .httpOnly(true)
                .path("/api/v1/auth")
                .maxAge(0)
                .build();

        when(refreshTokenCookieFactory.clear())
                .thenReturn(clearedCookie);

        mockMvc.perform(post("/auth/logout")
                        .cookie(new jakarta.servlet.http.Cookie(
                                "driftify_refresh_token",
                                RAW_REFRESH_TOKEN
                        )))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""))
                .andExpect(cookie().value("driftify_refresh_token", ""))
                .andExpect(cookie().path("driftify_refresh_token", "/api/v1/auth"))
                .andExpect(cookie().httpOnly("driftify_refresh_token", true))
                .andExpect(cookie().maxAge("driftify_refresh_token", 0));

        verify(refreshTokenService).logout(RAW_REFRESH_TOKEN);
        verify(refreshTokenCookieFactory).clear();
    }

    @Test
    void shouldTreatLogoutWithoutRefreshTokenCookieAsSuccessful() throws Exception {
        ResponseCookie clearedCookie = ResponseCookie.from(
                        "driftify_refresh_token",
                        ""
                )
                .httpOnly(true)
                .path("/api/v1/auth")
                .maxAge(0)
                .build();

        when(refreshTokenCookieFactory.clear())
                .thenReturn(clearedCookie);

        mockMvc.perform(post("/auth/logout"))
                .andExpect(status().isNoContent())
                .andExpect(cookie().value("driftify_refresh_token", ""))
                .andExpect(cookie().path("driftify_refresh_token", "/api/v1/auth"))
                .andExpect(cookie().httpOnly("driftify_refresh_token", true))
                .andExpect(cookie().maxAge("driftify_refresh_token", 0));

        verify(refreshTokenService).logout(null);
        verify(refreshTokenCookieFactory).clear();
    }

    @Test
    void shouldReturnUnauthorizedWhenCredentialsAreInvalid() throws Exception {
        when(authService.authenticate(any(AuthenticationRequest.class)))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        mockMvc.perform(post("/auth/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "drift_user",
                                  "password": "wrong-password"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(304))
                .andExpect(jsonPath("$.businessErrorDescription").value(
                        "Invalid username or password"
                ))
                .andExpect(jsonPath("$.error").value("Bad credentials"));

        verify(authService).authenticate(any(AuthenticationRequest.class));
    }

    @Test
    void shouldReturnForbiddenWhenAccountIsTemporarilyLocked() throws Exception {
        when(authService.authenticate(any(AuthenticationRequest.class)))
                .thenThrow(new LockedException("This account has been temporarily locked"));

        mockMvc.perform(post("/auth/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "drift_user",
                                  "password": "wrong-password"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(302))
                .andExpect(jsonPath("$.businessErrorDescription").value(
                        "This account has been temporarily locked"
                ))
                .andExpect(jsonPath("$.error").value(
                        "This account has been temporarily locked"
                ));

        verify(authService).authenticate(any(AuthenticationRequest.class));
    }
}
