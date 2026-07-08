package com.driftify.validation.validator;

import com.driftify.model.dto.CarSearchRequestDTO;
import com.driftify.validation.annotation.ValidPriceRange;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class PriceRangeValidator implements ConstraintValidator<ValidPriceRange, CarSearchRequestDTO> {

    @Override
    public boolean isValid(CarSearchRequestDTO searchRequestDTO, ConstraintValidatorContext context) {
        if (searchRequestDTO.getMinPrice() == null || searchRequestDTO.getMaxPrice() == null) {
            return true;
        }
        if (searchRequestDTO.getMinPrice().compareTo(searchRequestDTO.getMaxPrice()) <= 0) {
            return true;
        }

        context.disableDefaultConstraintViolation();

        context
                .buildConstraintViolationWithTemplate((context.getDefaultConstraintMessageTemplate()))
                .addPropertyNode("maxPrice")
                .addConstraintViolation();

        return false;
    }
}
