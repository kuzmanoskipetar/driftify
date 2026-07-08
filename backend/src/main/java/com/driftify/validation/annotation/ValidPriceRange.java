package com.driftify.validation.annotation;

import com.driftify.validation.validator.PriceRangeValidator;
import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

@Documented
@Constraint(validatedBy = PriceRangeValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidPriceRange {
    String message() default "Minimum price cannot exceed maximum price";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}