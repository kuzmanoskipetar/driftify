package com.driftify.task;

import com.driftify.model.Role;
import com.driftify.model.User;
import com.driftify.model.enumeration.RoleName;
import com.driftify.repository.RoleRepository;
import com.driftify.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.ApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DataSeederTest {

    private static final String ADMIN_USERNAME = "drift_admin";
    private static final String ADMIN_EMAIL = "admin@driftify.com";
    private static final String ADMIN_PASSWORD = " AdminSecret123 ";
    private static final String ADMIN_PHONE_NUMBER = "+38970123456";
    private static final String ENCODED_PASSWORD = "encoded-admin-password";

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private ApplicationArguments applicationArguments;

    private DataSeeder dataSeeder;

    @BeforeEach
    void setUp() {
        dataSeeder = new DataSeeder(
                roleRepository,
                userRepository,
                passwordEncoder
        );

        ReflectionTestUtils.setField(
                dataSeeder,
                "adminUsername",
                "  DRIFT_ADMIN  "
        );

        ReflectionTestUtils.setField(
                dataSeeder,
                "adminEmail",
                "  ADMIN@DRIFTIFY.COM  "
        );

        ReflectionTestUtils.setField(
                dataSeeder,
                "adminPassword",
                ADMIN_PASSWORD
        );

        ReflectionTestUtils.setField(
                dataSeeder,
                "adminPhoneNumber",
                "  +38970123456  "
        );
    }

    @Test
    void shouldCreateMissingRolesAndNormalizedAdminUser() {
        Role adminRole = createRole(2L, RoleName.ROLE_ADMIN);

        when(roleRepository.findByName(RoleName.ROLE_USER))
                .thenReturn(Optional.empty());

        when(roleRepository.findByName(RoleName.ROLE_ADMIN))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(adminRole));

        when(userRepository.findUserByUsernameIgnoreCase(ADMIN_USERNAME))
                .thenReturn(Optional.empty());

        when(userRepository.existsByEmailIgnoreCase(ADMIN_EMAIL))
                .thenReturn(false);

        when(userRepository.existsByPhoneNumber(ADMIN_PHONE_NUMBER))
                .thenReturn(false);

        when(passwordEncoder.encode(ADMIN_PASSWORD))
                .thenReturn(ENCODED_PASSWORD);

        dataSeeder.run(applicationArguments);

        ArgumentCaptor<Role> roleCaptor = ArgumentCaptor.forClass(Role.class);

        verify(roleRepository, times(2)).save(roleCaptor.capture());

        Set<RoleName> createdRoles = roleCaptor.getAllValues()
                .stream()
                .map(Role::getName)
                .collect(Collectors.toSet());

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);

        verify(userRepository).save(userCaptor.capture());

        User savedAdmin = userCaptor.getValue();

        assertAll(
                () -> assertEquals(
                        Set.of(
                                RoleName.ROLE_USER,
                                RoleName.ROLE_ADMIN
                        ),
                        createdRoles
                ),
                () -> assertEquals(ADMIN_USERNAME, savedAdmin.getUsername()),
                () -> assertEquals("Admin", savedAdmin.getFirstName()),
                () -> assertEquals("Driftify", savedAdmin.getLastName()),
                () -> assertEquals(ADMIN_EMAIL, savedAdmin.getEmail()),
                () -> assertEquals(
                        ADMIN_PHONE_NUMBER,
                        savedAdmin.getPhoneNumber()
                ),
                () -> assertEquals(ENCODED_PASSWORD, savedAdmin.getPassword()),
                () -> assertEquals(1, savedAdmin.getRoles().size()),
                () -> assertSame(adminRole, savedAdmin.getRoles().get(0)),
                () -> assertTrue(savedAdmin.isEmailVerified()),
                () -> assertFalse(savedAdmin.isPhoneNumberVerified())
        );

        verify(passwordEncoder).encode(ADMIN_PASSWORD);
    }

    @Test
    void shouldLeaveExistingAdminUserUnchanged() {
        Role userRole = createRole(1L, RoleName.ROLE_USER);
        Role adminRole = createRole(2L, RoleName.ROLE_ADMIN);

        User existingAdmin = User.builder()
                .id(10L)
                .username(ADMIN_USERNAME)
                .roles(List.of(adminRole))
                .build();

        stubExistingRoles(userRole, adminRole);

        when(userRepository.findUserByUsernameIgnoreCase(ADMIN_USERNAME))
                .thenReturn(Optional.of(existingAdmin));

        dataSeeder.run(applicationArguments);

        verify(roleRepository, never()).save(any(Role.class));
        verify(userRepository, never()).existsByEmailIgnoreCase(anyString());
        verify(userRepository, never()).existsByPhoneNumber(anyString());
        verify(userRepository, never()).save(any(User.class));

        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void shouldRejectConfiguredAdminUsernameUsedByNonAdminUser() {
        Role userRole = createRole(1L, RoleName.ROLE_USER);
        Role adminRole = createRole(2L, RoleName.ROLE_ADMIN);

        User existingUser = User.builder()
                .id(10L)
                .username(ADMIN_USERNAME)
                .roles(List.of(userRole))
                .build();

        stubExistingRoles(userRole, adminRole);

        when(userRepository.findUserByUsernameIgnoreCase(ADMIN_USERNAME))
                .thenReturn(Optional.of(existingUser));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> dataSeeder.run(applicationArguments)
        );

        assertEquals(
                "Configured admin username is already used by a non-admin user",
                exception.getMessage()
        );

        verify(userRepository, never()).save(any(User.class));

        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void shouldRejectConfiguredAdminEmailUsedByAnotherUser() {
        Role userRole = createRole(1L, RoleName.ROLE_USER);
        Role adminRole = createRole(2L, RoleName.ROLE_ADMIN);

        stubExistingRoles(userRole, adminRole);

        when(userRepository.findUserByUsernameIgnoreCase(ADMIN_USERNAME))
                .thenReturn(Optional.empty());

        when(userRepository.existsByEmailIgnoreCase(ADMIN_EMAIL))
                .thenReturn(true);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> dataSeeder.run(applicationArguments)
        );

        assertEquals(
                "Configured admin email is already used by another user",
                exception.getMessage()
        );

        verify(userRepository, never()).existsByPhoneNumber(anyString());
        verify(userRepository, never()).save(any(User.class));

        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void shouldRejectConfiguredAdminPhoneNumberUsedByAnotherUser() {
        Role userRole = createRole(1L, RoleName.ROLE_USER);
        Role adminRole = createRole(2L, RoleName.ROLE_ADMIN);

        stubExistingRoles(userRole, adminRole);

        when(userRepository.findUserByUsernameIgnoreCase(ADMIN_USERNAME))
                .thenReturn(Optional.empty());

        when(userRepository.existsByEmailIgnoreCase(ADMIN_EMAIL))
                .thenReturn(false);

        when(userRepository.existsByPhoneNumber(ADMIN_PHONE_NUMBER))
                .thenReturn(true);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> dataSeeder.run(applicationArguments)
        );

        assertEquals(
                "Configured admin phone number is already used by another user",
                exception.getMessage()
        );

        verify(userRepository, never()).save(any(User.class));

        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void shouldRejectStartupWhenAdminRoleCannotBeLoadedAfterSeeding() {
        when(roleRepository.findByName(RoleName.ROLE_USER))
                .thenReturn(Optional.empty());

        when(roleRepository.findByName(RoleName.ROLE_ADMIN))
                .thenReturn(Optional.empty());

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> dataSeeder.run(applicationArguments)
        );

        assertEquals(
                "ROLE_ADMIN was not created during role seeding",
                exception.getMessage()
        );

        verify(userRepository, never()).findUserByUsernameIgnoreCase(anyString());
        verify(userRepository, never()).save(any(User.class));

        verifyNoInteractions(passwordEncoder);
    }

    private void stubExistingRoles(Role userRole, Role adminRole) {
        when(roleRepository.findByName(RoleName.ROLE_USER))
                .thenReturn(Optional.of(userRole));

        when(roleRepository.findByName(RoleName.ROLE_ADMIN))
                .thenReturn(Optional.of(adminRole));
    }

    private Role createRole(Long roleId, RoleName roleName) {
        return Role.builder()
                .id(roleId)
                .name(roleName)
                .build();
    }
}