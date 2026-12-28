package com.driftify.car.listing.config;

import com.driftify.car.listing.model.enumeration.FuelType;
import org.springframework.core.convert.converter.Converter;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;

@Component
public class FuelTypeConverter implements Converter<String, FuelType> {

    @Override
    public FuelType convert(@NonNull String source) {
        return FuelType.fromString(source);
    }
}
