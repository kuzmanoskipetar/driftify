package com.driftify.task;

import com.driftify.model.Role;
import com.driftify.model.User;
import com.driftify.model.enumeration.RoleName;
import com.driftify.repository.RoleRepository;
import com.driftify.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@RequiredArgsConstructor
public class DataSeeder implements ApplicationRunner {

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${application.admin.username}")
    private String adminUsername;

    @Value("${application.admin.email}")
    private String adminEmail;

    @Value("${application.admin.password}")
    private String adminPassword;

    @Value("${application.admin.phone-number}")
    private String adminPhoneNumber;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seedRoles();
        seedAdminUser();
    }

    private void seedRoles() {
        for (RoleName roleName : RoleName.values()) {
            if (roleRepository.findByName(roleName).isEmpty()) {
                roleRepository.save(Role.builder()
                                .name(roleName)
                                .build()
                );
            }
        }
    }

    private void seedAdminUser() {
        if (userRepository.findUserByUsername(adminUsername).isPresent()) {
            return;
        }

        Role adminRole = roleRepository.findByName(RoleName.ROLE_ADMIN)
                .orElseThrow(() -> new IllegalStateException("ROLE_ADMIN not found after seeding"));

        userRepository.save(User.builder()
                .username(adminUsername)
                .firstName("Admin")
                .lastName("Driftify")
                .email(adminEmail)
                .phoneNumber(adminPhoneNumber)
                .password(passwordEncoder.encode(adminPassword))
                .roles(List.of(adminRole))
                .isEmailVerified(true)
                .isPhoneNumberVerified(false)
                .build()
        );
    }
}