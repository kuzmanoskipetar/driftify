package com.driftify.car.search.validation.validator;

import com.driftify.car.search.dto.CarSearchRequestDTO;
import com.driftify.car.search.validation.annotation.ValidDateRange;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.time.Clock;
import java.time.LocalDate;

public class DateRangeValidator implements ConstraintValidator<ValidDateRange, CarSearchRequestDTO> {

    private final Clock clock;

    public DateRangeValidator(Clock clock) {
        this.clock = clock;
    }

    @Override
    public boolean isValid(CarSearchRequestDTO searchRequest, ConstraintValidatorContext context) {
        if (searchRequest == null) {
            return true;
        }

        LocalDate startDate = searchRequest.getStartDate();
        LocalDate endDate = searchRequest.getEndDate();

        if (startDate == null && endDate == null) {
            return true;
        }

        if (startDate == null || endDate == null) {
            String missingField = startDate == null
                    ? "startDate"
                    : "endDate";

            return addViolation(context, missingField, "Start date and end date must be provided together.");
        }

        if (startDate.isBefore(LocalDate.now(clock))) {
            return addViolation(context, "startDate", "Start date cannot be in the past.");
        }

        if (!startDate.isBefore(endDate)) {
            return addViolation(context, "endDate", "End date must be after start date.");
        }

        return true;
    }

    private boolean addViolation(ConstraintValidatorContext context, String propertyName, String message) {
        context.disableDefaultConstraintViolation();

        context.buildConstraintViolationWithTemplate(message)
                .addPropertyNode(propertyName)
                .addConstraintViolation();

        return false;
    }
}
