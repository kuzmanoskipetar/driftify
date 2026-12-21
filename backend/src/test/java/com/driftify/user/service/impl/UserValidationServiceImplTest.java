package com.driftify.user.service.impl;

import com.driftify.user.exception.UserNotFoundException;
import com.driftify.user.model.User;
import com.driftify.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserValidationServiceImplTest {

    private static final Long USER_ID = 1L;

    @Mock
    private UserRepository userRepository;

    private UserValidationServiceImpl userValidationService;

    @BeforeEach
    void setUp() {
        userValidationService = new UserValidationServiceImpl(userRepository);
    }

    @Test
    void shouldReturnUserWhenUserExists() {
        User expectedUser = User.builder()
                .id(USER_ID)
                .build();

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(expectedUser));

        User actualUser = userValidationService.getUserOrThrow(USER_ID);

        assertSame(expectedUser, actualUser);
    }

    @Test
    void shouldRejectUserRetrievalWhenUserDoesNotExist() {
        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.empty());

        UserNotFoundException exception = assertThrows(
                UserNotFoundException.class,
                () -> userValidationService.getUserOrThrow(USER_ID)
        );

        assertEquals("User not found", exception.getMessage());
    }

    @Test
    void shouldAcceptExistenceCheckWhenUserExists() {
        when(userRepository.existsById(USER_ID))
                .thenReturn(true);

        assertDoesNotThrow(() -> userValidationService.verifyUserExists(USER_ID));
    }

    @Test
    void shouldRejectExistenceCheckWhenUserDoesNotExist() {
        when(userRepository.existsById(USER_ID))
                .thenReturn(false);

        UserNotFoundException exception = assertThrows(
                UserNotFoundException.class,
                () -> userValidationService.verifyUserExists(USER_ID)
        );

        assertEquals("User not found", exception.getMessage());
    }
}
