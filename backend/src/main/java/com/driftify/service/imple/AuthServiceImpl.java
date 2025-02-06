package com.driftify.service.imple;

import com.driftify.exception.RoleNotFoundException;
import com.driftify.model.Role;
import com.driftify.model.User;
import com.driftify.model.dto.RegistrationRequest;
import com.driftify.model.enumeration.RoleName;
import com.driftify.repository.RoleRepository;
import com.driftify.repository.UserRepository;
import com.driftify.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserRepository userRepository;

    @Override
    public void register(RegistrationRequest request) {
        Role role = roleRepository.findByName(RoleName.ROLE_USER)
                .orElseThrow(
                        () -> new RoleNotFoundException("Error: Role is not found.")
                );

        User user = User.builder()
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

        userRepository.save(user);
    }
}

