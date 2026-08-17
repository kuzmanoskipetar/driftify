package com.driftify.task;

import com.driftify.model.Role;
import com.driftify.model.User;
import com.driftify.model.enumeration.RoleName;
import com.driftify.repository.RoleRepository;
import com.driftify.repository.UserRepository;
import com.driftify.util.IdentityNormalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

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
        normalizeAdminIdentity();
        seedRoles();
        seedAdminUser();
    }

    private void normalizeAdminIdentity() {
        adminUsername = IdentityNormalizer.normalizeUsername(adminUsername);
        adminEmail = IdentityNormalizer.normalizeEmail(adminEmail);
        adminPhoneNumber = IdentityNormalizer.normalizePhoneNumber(adminPhoneNumber);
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
        Role adminRole = getAdminRole();

        Optional<User> existingUser = userRepository.findUserByUsernameIgnoreCase(adminUsername);

        if (existingUser.isPresent()) {
            validateExistingAdmin(existingUser.get());
            return;
        }

        validateAdminIdentityAvailability();

        User admin = buildAdminUser(adminRole);

        userRepository.save(admin);
    }

    private Role getAdminRole() {
        return roleRepository
                .findByName(RoleName.ROLE_ADMIN)
                .orElseThrow(() -> new IllegalStateException("ROLE_ADMIN was not created during role seeding"));
    }

    private void validateExistingAdmin(User existingUser) {
        boolean hasAdminRole = existingUser
                .getRoles()
                .stream()
                .anyMatch(role -> role.getName() == RoleName.ROLE_ADMIN);

        if (!hasAdminRole) {
            throw new IllegalStateException("Configured admin username is already used by a non-admin user");
        }
    }

    private void validateAdminIdentityAvailability() {
        if (userRepository.existsByEmailIgnoreCase(adminEmail)) {
            throw new IllegalStateException("Configured admin email is already used by another user");
        }

        if (userRepository.existsByPhoneNumber(adminPhoneNumber)) {
            throw new IllegalStateException("Configured admin phone number is already used by another user");
        }
    }

    private User buildAdminUser(Role adminRole) {
        return User.builder()
                .username(adminUsername)
                .firstName("Admin")
                .lastName("Driftify")
                .email(adminEmail)
                .phoneNumber(adminPhoneNumber)
                .password(passwordEncoder.encode(adminPassword))
                .roles(List.of(adminRole))
                .isEmailVerified(true)
                .isPhoneNumberVerified(false)
                .build();
    }
}