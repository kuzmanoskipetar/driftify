package com.driftify.car.search.validation.validator;

import com.driftify.car.search.dto.CarSearchRequestDTO;
import com.driftify.car.search.validation.annotation.ValidPriceRange;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.math.BigDecimal;

public class PriceRangeValidator implements ConstraintValidator<ValidPriceRange, CarSearchRequestDTO> {

    @Override
    public boolean isValid(CarSearchRequestDTO searchRequest, ConstraintValidatorContext context) {
        if (searchRequest == null) {
            return true;
        }

        BigDecimal minPrice = searchRequest.getMinPrice();
        BigDecimal maxPrice = searchRequest.getMaxPrice();

        if (minPrice == null || maxPrice == null) {
            return true;
        }
        if (minPrice.compareTo(maxPrice) <= 0) {
            return true;
        }

        context.disableDefaultConstraintViolation();

        context.buildConstraintViolationWithTemplate((context.getDefaultConstraintMessageTemplate()))
                .addPropertyNode("maxPrice")
                .addConstraintViolation();

        return false;
    }
}
