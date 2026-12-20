package com.driftify.auth.service.impl;

import com.driftify.user.model.User;
import com.driftify.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserDetailsServiceImplTest {

    private static final String USERNAME = "drift_user";

    @Mock
    private UserRepository userRepository;

    private UserDetailsServiceImpl userDetailsService;

    @BeforeEach
    void setUp() {
        userDetailsService = new UserDetailsServiceImpl(userRepository);
    }

    @Test
    void shouldLoadUserByUsernameIgnoringCase() {
        User expectedUser = User.builder()
                .id(1L)
                .username(USERNAME)
                .build();

        when(userRepository.findUserByUsernameIgnoreCase(USERNAME))
                .thenReturn(Optional.of(expectedUser));

        UserDetails actualUser = userDetailsService.loadUserByUsername(USERNAME);

        assertSame(expectedUser, actualUser);

        verify(userRepository).findUserByUsernameIgnoreCase(USERNAME);
    }

    @Test
    void shouldRejectUnknownUsername() {
        when(userRepository.findUserByUsernameIgnoreCase(USERNAME))
                .thenReturn(Optional.empty());

        UsernameNotFoundException exception = assertThrows(
                UsernameNotFoundException.class,
                () -> userDetailsService.loadUserByUsername(USERNAME)
        );

        assertEquals(
                "User not found with username: " + USERNAME,
                exception.getMessage()
        );

        verify(userRepository).findUserByUsernameIgnoreCase(USERNAME);
    }
}