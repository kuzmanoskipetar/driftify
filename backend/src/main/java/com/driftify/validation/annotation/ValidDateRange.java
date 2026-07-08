package com.driftify.validation.annotation;

import com.driftify.validation.validator.DateRangeValidator;
import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

@Documented
@Constraint(validatedBy = DateRangeValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidDateRange {
    String message() default "Start date cannot be after end date";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
