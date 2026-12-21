package com.driftify.auth.service.impl;

import com.driftify.auth.exception.EmailAlreadyExistsException;
import com.driftify.auth.exception.RoleNotFoundException;
import com.driftify.auth.exception.UsernameAlreadyExistsException;
import com.driftify.user.model.Role;
import com.driftify.user.model.User;
import com.driftify.auth.dto.AuthenticationRequest;
import com.driftify.auth.dto.AuthenticationResponse;
import com.driftify.auth.dto.RegistrationRequest;
import com.driftify.user.model.enumeration.RoleName;
import com.driftify.user.repository.RoleRepository;
import com.driftify.user.repository.UserRepository;
import com.driftify.auth.service.AuthService;
import com.driftify.auth.email.service.EmailVerificationTokenIssuanceService;
import com.driftify.auth.service.JwtService;
import com.driftify.auth.login.service.LoginAttemptService;
import com.driftify.auth.refreshtoken.service.RefreshTokenIssuanceService;
import com.driftify.auth.service.AuthenticatedSession;
import com.driftify.auth.email.service.EmailVerificationRequestedEvent;
import com.driftify.auth.email.service.IssuedEmailVerificationToken;
import com.driftify.auth.refreshtoken.service.IssuedRefreshToken;
import com.driftify.util.IdentityNormalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserRepository userRepository;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenIssuanceService refreshTokenIssuanceService;
    private final LoginAttemptService loginAttemptService;
    private final EmailVerificationTokenIssuanceService emailVerificationTokenIssuanceService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    @Override
    public Long register(RegistrationRequest request) {
        NormalizedRegistrationData registrationData = normalizeRegistrationData(request);

        validateUniqueRegistrationFields(registrationData);

        User user = buildUser(registrationData, getUserRole());

        User savedUser = userRepository.save(user);

        IssuedEmailVerificationToken verificationToken = emailVerificationTokenIssuanceService.issueToken(savedUser.getId());

        eventPublisher.publishEvent(new EmailVerificationRequestedEvent(
                savedUser.getEmail(),
                savedUser.getFirstName(),
                verificationToken.value(),
                verificationToken.expiresAt()
        ));

        return savedUser.getId();
    }

    @Override
    public AuthenticatedSession authenticate(AuthenticationRequest request) {
        String username = IdentityNormalizer.normalizeUsername(request.getUsername());
        loginAttemptService.unlockIfLockExpired(username);

        Authentication authenticate;

        try {
            authenticate = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            username,
                            request.getPassword()
                    )
            );
        } catch (BadCredentialsException exception) {
            if (loginAttemptService.recordFailedAttemptAndCheckLocked(username)) {
                throw new LockedException("This account has been temporarily locked", exception);
            }

            throw exception;
        }

        User user = (User) authenticate.getPrincipal();
        loginAttemptService.resetFailedAttemptsAfterSuccessfulAuthentication(user.getId());
        String jwt = jwtService.generateToken(user);
        IssuedRefreshToken refreshToken = refreshTokenIssuanceService.issueToken(user.getId());

        AuthenticationResponse response = AuthenticationResponse.builder()
                .token(jwt)
                .build();

        return new AuthenticatedSession(response, refreshToken);
    }

    private void validateUniqueRegistrationFields(NormalizedRegistrationData registrationData) {
        if (userRepository.existsByUsernameIgnoreCase(registrationData.username())) {
            throw new UsernameAlreadyExistsException("Error: Username " + registrationData.username() + " is already taken.");
        }

        if (userRepository.existsByEmailIgnoreCase(registrationData.email())) {
            throw new EmailAlreadyExistsException("Error: Email is already in use.");
        }

    }

    private Role getUserRole() {
        return roleRepository.findByName(RoleName.ROLE_USER)
                .orElseThrow(() -> new RoleNotFoundException("Error: Role is not found."));
    }

    private User buildUser(NormalizedRegistrationData registrationData, Role role) {
        return User.builder()
                .username(registrationData.username())
                .firstName(registrationData.firstName())
                .lastName(registrationData.lastName())
                .password(passwordEncoder.encode(registrationData.password()))
                .roles(List.of(role))
                .email(registrationData.email())
                .phoneNumber(registrationData.phoneNumber())
                .isEmailVerified(false)
                .build();
    }

    private NormalizedRegistrationData normalizeRegistrationData(RegistrationRequest request) {
        return new NormalizedRegistrationData(
                IdentityNormalizer.normalizeUsername(request.getUsername()),
                IdentityNormalizer.normalizeName(request.getFirstName()),
                IdentityNormalizer.normalizeName(request.getLastName()),
                request.getPassword(),
                IdentityNormalizer.normalizeEmail(request.getEmail()),
                IdentityNormalizer.normalizePhoneNumber(request.getPhoneNumber())
        );
    }

    private record NormalizedRegistrationData(
            String username,
            String firstName,
            String lastName,
            String password,
            String email,
            String phoneNumber
    ){}
}

