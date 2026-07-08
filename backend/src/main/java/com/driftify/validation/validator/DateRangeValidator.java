package com.driftify.validation.validator;

import com.driftify.model.dto.CarSearchRequestDTO;
import com.driftify.validation.annotation.ValidDateRange;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class DateRangeValidator implements ConstraintValidator<ValidDateRange, CarSearchRequestDTO> {

    @Override
    public boolean isValid(CarSearchRequestDTO searchRequestDTO, ConstraintValidatorContext context) {
        if (searchRequestDTO.getStartDate() == null || searchRequestDTO.getEndDate() == null) {
            return true;
        }

        if (!searchRequestDTO.getStartDate().isAfter(searchRequestDTO.getEndDate())) {
            return true;
        }

        context.disableDefaultConstraintViolation();

        context
                .buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("endDate")
                .addConstraintViolation();

        return false;
    }
}