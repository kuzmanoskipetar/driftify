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
import com.driftify.service.AuthService;
import com.driftify.service.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserRepository userRepository;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    @Transactional
    @Override
    public Long register(RegistrationRequest request) {
        validateUniqueRegistrationFields(request);

        User user = buildUser(request, getUserRole());

        User savedUser = userRepository.save(user);

        return savedUser.getId();
    }

    @Override
    public AuthenticationResponse authenticate(AuthenticationRequest request) {
        Authentication authenticate = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getUsername(),
                        request.getPassword()
                )
        );

        HashMap<String, Object> claims = new HashMap<>();
        User user = (User) authenticate.getPrincipal();
        claims.put("fullName", user.getFirstName() + " " + user.getLastName());
        String jwt = jwtService.generateToken(claims, user);

        return AuthenticationResponse.builder()
                .token(jwt)
                .build();
    }

    private void validateUniqueRegistrationFields(RegistrationRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new UsernameAlreadyExistsException("Error: Username " + request.getUsername() + " is already taken.");
        }

        if (userRepository.existsByEmail(request.getEmail())) {
            throw new EmailAlreadyExistsException("Error: Email is already in use.");
        }

        if (userRepository.existsByPhoneNumber(request.getPhoneNumber())) {
            throw new PhoneNumberAlreadyExistsException("Phone number is already in use");
        }
    }

    private Role getUserRole() {
        return roleRepository.findByName(RoleName.ROLE_USER)
                .orElseThrow(() -> new RoleNotFoundException("Error: Role is not found."));
    }

    private User buildUser(RegistrationRequest request, Role role) {
        return User.builder()
                .username(request.getUsername())
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .password(passwordEncoder.encode(request.getPassword()))
                .roles(List.of(role))
                .email(request.getEmail())
                .phoneNumber(request.getPhoneNumber())
                .isEmailVerified(false)
                .isPhoneNumberVerified(false)
                .build();
    }
}

