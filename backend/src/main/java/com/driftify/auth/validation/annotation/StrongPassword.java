package com.driftify.auth.validation.annotation;

import com.driftify.auth.validation.validator.StrongPasswordValidator;
import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

@Documented
@Constraint(validatedBy = StrongPasswordValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface StrongPassword {

    String message() default "Password must be between 8 and 128 characters long and include uppercase, lowercase, number, and special characters";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
