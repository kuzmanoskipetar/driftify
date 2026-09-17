package com.driftify.repository;

import com.driftify.model.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Testcontainers
class UserRepositoryTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("driftify_test")
                    .withUsername("test")
                    .withPassword("test");

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private UserRepository userRepository;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void shouldFindUsernameAndEmailIgnoringCase() {
        User user = saveUser("drift_user", "drift-user@driftify.com", "+38970000301");

        User foundUser = userRepository.findUserByUsernameIgnoreCase("DRIFT_USER").orElseThrow();

        assertAll(
                () -> assertSame(user, foundUser),
                () -> assertTrue(userRepository.existsByUsernameIgnoreCase("DrIfT_UsEr")),
                () -> assertTrue(userRepository.existsByEmailIgnoreCase("DRIFT-USER@DRIFTIFY.COM")),
                () -> assertFalse(userRepository.existsByUsernameIgnoreCase("missing_user")),
                () -> assertFalse(userRepository.existsByEmailIgnoreCase("missing@driftify.com"))
        );
    }

    @Test
    void shouldExcludeCurrentUserWhenCheckingPhoneNumber() {
        User firstUser = saveUser("first_phone_user", "first-phone-user@driftify.com", "+38970000311");
        User secondUser = saveUser("second_phone_user", "second-phone-user@driftify.com", "+38970000312");

        assertAll(
                () -> assertTrue(userRepository.existsByPhoneNumber("+38970000311")),
                () -> assertFalse(userRepository.existsByPhoneNumberAndIdNot("+38970000311", firstUser.getId())),
                () -> assertTrue(userRepository.existsByPhoneNumberAndIdNot("+38970000311", secondUser.getId()))
        );
    }

    @Test
    void shouldRejectDuplicateUsername() {
        saveUser("duplicate_username", "first-username@driftify.com", "+38970000321");

        User duplicateUser = buildUser("duplicate_username", "second-username@driftify.com", "+38970000322");

        assertThrows(
                DataIntegrityViolationException.class,
                () -> userRepository.saveAndFlush(duplicateUser)
        );
    }

    @Test
    void shouldRejectDuplicateEmail() {
        saveUser("first_email_user", "duplicate-email@driftify.com", "+38970000331");

        User duplicateUser = buildUser("second_email_user", "duplicate-email@driftify.com", "+38970000332");

        assertThrows(
                DataIntegrityViolationException.class,
                () -> userRepository.saveAndFlush(duplicateUser)
        );
    }

    @Test
    void shouldRejectDuplicatePhoneNumber() {
        saveUser("first_phone_duplicate", "first-phone-duplicate@driftify.com", "+38970000341");

        User duplicateUser = buildUser("second_phone_duplicate", "second-phone-duplicate@driftify.com", "+38970000341");

        assertThrows(
                DataIntegrityViolationException.class,
                () -> userRepository.saveAndFlush(duplicateUser)
        );
    }

    @ParameterizedTest
    @MethodSource("nonCanonicalIdentities")
    void shouldRejectNonCanonicalIdentityValues(String username, String email, String phoneNumber) {
        User user = buildUser(username, email, phoneNumber);

        assertThrows(
                DataIntegrityViolationException.class,
                () -> userRepository.saveAndFlush(user)
        );
    }

    private static Stream<Arguments> nonCanonicalIdentities() {
        return Stream.of(
                Arguments.of("UPPERCASE_USERNAME", "uppercase-username@driftify.com", "+38970000351"),
                Arguments.of("uppercase_email_user", "UPPERCASE-EMAIL@DRIFTIFY.COM", "+38970000352"),
                Arguments.of("spaced_phone_user", "spaced-phone@driftify.com", " +38970000353 ")
        );
    }

    private User saveUser(String username, String email, String phoneNumber
    ) {
        return entityManager.persistAndFlush(buildUser(username, email, phoneNumber));
    }

    private User buildUser(String username, String email, String phoneNumber) {
        return User.builder()
                .username(username)
                .firstName("Test")
                .lastName("User")
                .password("password")
                .email(email)
                .phoneNumber(phoneNumber)
                .build();
    }
}