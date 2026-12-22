package com.driftify.auth.validation.validator;

import com.driftify.auth.validation.annotation.StrongPassword;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class StrongPasswordValidator implements ConstraintValidator<StrongPassword, String> {

    private static final int MINIMUM_LENGTH = 8;
    private static final int MAXIMUM_LENGTH = 128;

    @Override
    public boolean isValid(String password, ConstraintValidatorContext context) {
        if (password == null) {
            return true;
        }

        int[] characters = password.codePoints().toArray();

        if (characters.length < MINIMUM_LENGTH || characters.length > MAXIMUM_LENGTH) {
            return false;
        }

        boolean hasUppercase = false;
        boolean hasLowercase = false;
        boolean hasDigit = false;
        boolean hasSpecialCharacter = false;

        for (int character : characters) {
            hasUppercase = hasUppercase || Character.isUpperCase(character);
            hasLowercase = hasLowercase || Character.isLowerCase(character);
            hasDigit = hasDigit || Character.isDigit(character);
            hasSpecialCharacter = hasSpecialCharacter || (!Character.isLetterOrDigit(character) && !Character.isWhitespace(character));
        }

        return hasUppercase && hasLowercase && hasDigit && hasSpecialCharacter;
    }
}
