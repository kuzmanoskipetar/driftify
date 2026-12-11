package com.driftify.service.imple;

import com.driftify.exception.EmailAlreadyExistsException;
import com.driftify.exception.PhoneNumberAlreadyExistsException;
import com.driftify.exception.RoleNotFoundException;
import com.driftify.exception.UsernameAlreadyExistsException;
import com.driftify.model.Role;
import com.driftify.model.User;
import com.driftify.model.dto.AuthenticationRequest;
import com.driftify.model.dto.AuthenticationResponse;
import com.driftify.model.dto.RegistrationRequest;
import com.driftify.model.enumeration.RoleName;
import com.driftify.repository.RoleRepository;
import com.driftify.repository.UserRepository;
import com.driftify.service.EmailVerificationTokenIssuanceService;
import com.driftify.service.JwtService;
import com.driftify.service.LoginAttemptService;
import com.driftify.service.RefreshTokenIssuanceService;
import com.driftify.service.auth.AuthenticatedSession;
import com.driftify.service.auth.EmailVerificationRequestedEvent;
import com.driftify.service.auth.IssuedEmailVerificationToken;
import com.driftify.service.auth.IssuedRefreshToken;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;
import java.util.Optional;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final Long USER_ID = 1L;

    private static final String USERNAME = "drift_user";
    private static final String EMAIL = "drift.user@example.com";
    private static final String PHONE_NUMBER = "+38970123456";
    private static final String PASSWORD = " Secret123 ";
    private static final String ENCODED_PASSWORD = "encoded-password";
    private static final String JWT = "generated-jwt";
    private static final String RAW_REFRESH_TOKEN = "raw-refresh-token";
    private static final String RAW_EMAIL_VERIFICATION_TOKEN = "raw-email-verification-token";
    private static final LocalDateTime EMAIL_VERIFICATION_EXPIRES_AT =
            LocalDateTime.of(2027, 1, 1, 12, 0);

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtService jwtService;

    @Mock
    private RefreshTokenIssuanceService refreshTokenIssuanceService;

    @Mock
    private LoginAttemptService loginAttemptService;

    @Mock
    private EmailVerificationTokenIssuanceService emailVerificationTokenIssuanceService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        authService = new AuthServiceImpl(
                roleRepository,
                passwordEncoder,
                userRepository,
                authenticationManager,
                jwtService,
                refreshTokenIssuanceService,
                loginAttemptService,
                emailVerificationTokenIssuanceService,
                eventPublisher
        );
    }

    @Test
    void shouldRegisterUserWithNormalizedIdentityData() {
        RegistrationRequest request = createRegistrationRequest();
        Role userRole = createUserRole();

        when(userRepository.existsByUsernameIgnoreCase(USERNAME))
                .thenReturn(false);

        when(userRepository.existsByEmailIgnoreCase(EMAIL))
                .thenReturn(false);

        when(userRepository.existsByPhoneNumber(PHONE_NUMBER))
                .thenReturn(false);

        when(roleRepository.findByName(RoleName.ROLE_USER))
                .thenReturn(Optional.of(userRole));

        when(passwordEncoder.encode(PASSWORD))
                .thenReturn(ENCODED_PASSWORD);

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> {
                    User user = invocation.getArgument(0);
                    user.setId(USER_ID);

                    return user;
                });

        IssuedEmailVerificationToken issuedVerificationToken =
                new IssuedEmailVerificationToken(
                        RAW_EMAIL_VERIFICATION_TOKEN,
                        EMAIL_VERIFICATION_EXPIRES_AT
                );

        when(emailVerificationTokenIssuanceService.issueToken(USER_ID))
                .thenReturn(issuedVerificationToken);

        Long createdUserId = authService.register(request);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);

        verify(userRepository).save(userCaptor.capture());

        User savedUser = userCaptor.getValue();

        assertAll(
                () -> assertEquals(USER_ID, createdUserId),
                () -> assertEquals(USERNAME, savedUser.getUsername()),
                () -> assertEquals("John", savedUser.getFirstName()),
                () -> assertEquals("Doe", savedUser.getLastName()),
                () -> assertEquals(EMAIL, savedUser.getEmail()),
                () -> assertEquals(PHONE_NUMBER, savedUser.getPhoneNumber()),
                () -> assertEquals(ENCODED_PASSWORD, savedUser.getPassword()),
                () -> assertEquals(1, savedUser.getRoles().size()),
                () -> assertSame(userRole, savedUser.getRoles().get(0)),
                () -> assertFalse(savedUser.isEmailVerified()),
                () -> assertFalse(savedUser.isPhoneNumberVerified())
        );

        verify(passwordEncoder).encode(PASSWORD);
        verify(emailVerificationTokenIssuanceService).issueToken(USER_ID);

        verify(eventPublisher).publishEvent(new EmailVerificationRequestedEvent(
                EMAIL,
                "John",
                RAW_EMAIL_VERIFICATION_TOKEN,
                EMAIL_VERIFICATION_EXPIRES_AT
        ));
    }

    @Test
    void shouldRejectRegistrationWhenUsernameAlreadyExists() {
        RegistrationRequest request = createRegistrationRequest();

        when(userRepository.existsByUsernameIgnoreCase(USERNAME))
                .thenReturn(true);

        UsernameAlreadyExistsException exception = assertThrows(
                UsernameAlreadyExistsException.class,
                () -> authService.register(request)
        );

        assertEquals(
                "Error: Username " + USERNAME + " is already taken.",
                exception.getMessage()
        );

        verify(userRepository, never()).existsByEmailIgnoreCase(anyString());
        verify(userRepository, never()).existsByPhoneNumber(anyString());

        verifyNoInteractions(
                roleRepository,
                passwordEncoder,
                authenticationManager,
                jwtService
        );

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void shouldRejectRegistrationWhenEmailAlreadyExists() {
        RegistrationRequest request = createRegistrationRequest();

        when(userRepository.existsByUsernameIgnoreCase(USERNAME))
                .thenReturn(false);

        when(userRepository.existsByEmailIgnoreCase(EMAIL))
                .thenReturn(true);

        EmailAlreadyExistsException exception = assertThrows(
                EmailAlreadyExistsException.class,
                () -> authService.register(request)
        );

        assertEquals(
                "Error: Email is already in use.",
                exception.getMessage()
        );

        verify(userRepository, never()).existsByPhoneNumber(anyString());

        verifyNoInteractions(
                roleRepository,
                passwordEncoder,
                authenticationManager,
                jwtService
        );

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void shouldRejectRegistrationWhenPhoneNumberAlreadyExists() {
        RegistrationRequest request = createRegistrationRequest();

        when(userRepository.existsByUsernameIgnoreCase(USERNAME))
                .thenReturn(false);

        when(userRepository.existsByEmailIgnoreCase(EMAIL))
                .thenReturn(false);

        when(userRepository.existsByPhoneNumber(PHONE_NUMBER))
                .thenReturn(true);

        PhoneNumberAlreadyExistsException exception = assertThrows(
                PhoneNumberAlreadyExistsException.class,
                () -> authService.register(request)
        );

        assertEquals(
                "Phone number is already in use.",
                exception.getMessage()
        );

        verifyNoInteractions(
                roleRepository,
                passwordEncoder,
                authenticationManager,
                jwtService
        );

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void shouldRejectRegistrationWhenDefaultRoleDoesNotExist() {
        RegistrationRequest request = createRegistrationRequest();

        when(userRepository.existsByUsernameIgnoreCase(USERNAME))
                .thenReturn(false);

        when(userRepository.existsByEmailIgnoreCase(EMAIL))
                .thenReturn(false);

        when(userRepository.existsByPhoneNumber(PHONE_NUMBER))
                .thenReturn(false);

        when(roleRepository.findByName(RoleName.ROLE_USER))
                .thenReturn(Optional.empty());

        RoleNotFoundException exception = assertThrows(
                RoleNotFoundException.class,
                () -> authService.register(request)
        );

        assertEquals(
                "Error: Role is not found.",
                exception.getMessage()
        );

        verifyNoInteractions(
                passwordEncoder,
                authenticationManager,
                jwtService
        );

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void shouldAuthenticateUserAndGenerateJwt() {
        AuthenticationRequest request = AuthenticationRequest.builder()
                .username("  DRIFT_USER  ")
                .password(PASSWORD)
                .build();

        User authenticatedUser = User.builder()
                .id(USER_ID)
                .username(USERNAME)
                .firstName("John")
                .lastName("Doe")
                .build();

        Authentication authentication = mock(Authentication.class);

        when(authenticationManager.authenticate(any(Authentication.class)))
                .thenReturn(authentication);

        when(authentication.getPrincipal())
                .thenReturn(authenticatedUser);

        when(jwtService.generateToken(anyMap(), same(authenticatedUser)))
                .thenReturn(JWT);

        IssuedRefreshToken issuedRefreshToken = new IssuedRefreshToken(
                RAW_REFRESH_TOKEN,
                LocalDateTime.of(2027, 1, 1, 12, 0)
        );

        when(refreshTokenIssuanceService.issueToken(USER_ID))
                .thenReturn(issuedRefreshToken);

        AuthenticatedSession authenticatedSession = authService.authenticate(request);

        ArgumentCaptor<Authentication> authenticationCaptor = ArgumentCaptor.forClass(Authentication.class);

        verify(authenticationManager).authenticate(authenticationCaptor.capture());

        Authentication submittedAuthenticationToken = authenticationCaptor.getValue();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> claimsCaptor = ArgumentCaptor.forClass(Map.class);

        verify(jwtService).generateToken(
                claimsCaptor.capture(),
                same(authenticatedUser)
        );

        Map<String, Object> claims = claimsCaptor.getValue();

        assertAll(
                () -> assertEquals(JWT, authenticatedSession.response().getToken()),
                () -> assertSame(issuedRefreshToken, authenticatedSession.refreshToken()),
                () -> assertEquals(USERNAME, submittedAuthenticationToken.getName()),
                () -> assertEquals(PASSWORD, submittedAuthenticationToken.getCredentials()),
                () -> assertEquals("John Doe", claims.get("fullName"))
        );

        verify(refreshTokenIssuanceService).issueToken(USER_ID);
        verify(loginAttemptService).unlockIfLockExpired(USERNAME);
        verify(loginAttemptService).resetFailedAttemptsAfterSuccessfulAuthentication(USER_ID);
    }

    @Test
    void shouldPropagateAuthenticationFailureWithoutGeneratingJwt() {
        AuthenticationRequest request = AuthenticationRequest.builder()
                .username(USERNAME)
                .password(PASSWORD)
                .build();

        BadCredentialsException authenticationFailure = new BadCredentialsException("Bad credentials");

        when(authenticationManager.authenticate(any(Authentication.class)))
                .thenThrow(authenticationFailure);

        when(loginAttemptService.recordFailedAttemptAndCheckLocked(USERNAME))
                .thenReturn(false);

        BadCredentialsException exception = assertThrows(
                BadCredentialsException.class,
                () -> authService.authenticate(request)
        );

        assertSame(authenticationFailure, exception);

        verify(loginAttemptService).unlockIfLockExpired(USERNAME);
        verify(loginAttemptService).recordFailedAttemptAndCheckLocked(USERNAME);
        verify(loginAttemptService, never())
                .resetFailedAttemptsAfterSuccessfulAuthentication(anyLong());

        verifyNoInteractions(
                jwtService,
                refreshTokenIssuanceService
        );
    }

    @Test
    void shouldLockAccountWhenMaximumFailedAttemptsIsReached() {
        AuthenticationRequest request = AuthenticationRequest.builder()
                .username(USERNAME)
                .password(PASSWORD)
                .build();

        BadCredentialsException authenticationFailure = new BadCredentialsException("Bad credentials");

        when(authenticationManager.authenticate(any(Authentication.class)))
                .thenThrow(authenticationFailure);

        when(loginAttemptService.recordFailedAttemptAndCheckLocked(USERNAME))
                .thenReturn(true);

        LockedException exception = assertThrows(
                LockedException.class,
                () -> authService.authenticate(request)
        );

        assertAll(
                () -> assertEquals("This account has been temporarily locked", exception.getMessage()),
                () -> assertSame(authenticationFailure, exception.getCause())
        );

        verify(loginAttemptService).unlockIfLockExpired(USERNAME);
        verify(loginAttemptService).recordFailedAttemptAndCheckLocked(USERNAME);
        verify(loginAttemptService, never())
                .resetFailedAttemptsAfterSuccessfulAuthentication(anyLong());

        verifyNoInteractions(
                jwtService,
                refreshTokenIssuanceService
        );
    }

    private RegistrationRequest createRegistrationRequest() {
        return RegistrationRequest.builder()
                .username("  DRIFT_USER  ")
                .firstName("  John  ")
                .lastName("  Doe  ")
                .password(PASSWORD)
                .email("  DRIFT.USER@EXAMPLE.COM  ")
                .phoneNumber("  +38970123456  ")
                .build();
    }

    private Role createUserRole() {
        return Role.builder()
                .id(1L)
                .name(RoleName.ROLE_USER)
                .build();
    }
}
