package com.driftify.car.search.validation.annotation;

import com.driftify.car.search.validation.validator.DateRangeValidator;
import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

@Documented
@Constraint(validatedBy = DateRangeValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidDateRange {
    String message() default "End date must be after start date.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
