package com.driftify.auth.validation.validator;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StrongPasswordValidatorTest {

    private final StrongPasswordValidator validator = new StrongPasswordValidator();

    @Test
    void shouldAcceptPasswordThatMeetsPolicy() {
        assertTrue(validator.isValid("StrongPassword1!", null));
    }

    @Test
    void shouldAcceptUnicodeCharacters() {
        assertTrue(validator.isValid("СилнаЛозинка1🔐", null));
    }

    @Test
    void shouldRejectPasswordShorterThanMinimumLength() {
        assertFalse(validator.isValid("Aa1!aaa", null));
    }

    @Test
    void shouldRejectPasswordLongerThanMaximumLength() {
        assertFalse(validator.isValid("Aa1!" + "a".repeat(125), null));
    }

    @Test
    void shouldRejectPasswordWithoutUppercaseCharacter() {
        assertFalse(validator.isValid("password1!", null));
    }

    @Test
    void shouldRejectPasswordWithoutLowercaseCharacter() {
        assertFalse(validator.isValid("PASSWORD1!", null));
    }

    @Test
    void shouldRejectPasswordWithoutDigit() {
        assertFalse(validator.isValid("Password!", null));
    }

    @Test
    void shouldRejectPasswordWithoutSpecialCharacter() {
        assertFalse(validator.isValid("Password1", null));
    }

    @Test
    void shouldNotTreatWhitespaceAsSpecialCharacter() {
        assertFalse(validator.isValid("Password1 ", null));
    }

    @Test
    void shouldLeaveNullValidationToNotBlankConstraint() {
        assertTrue(validator.isValid(null, null));
    }
}
