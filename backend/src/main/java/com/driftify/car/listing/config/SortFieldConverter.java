package com.driftify.car.listing.config;

import com.driftify.car.listing.model.enumeration.SortField;
import org.springframework.core.convert.converter.Converter;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;

@Component
public class SortFieldConverter implements Converter<String, SortField> {

    @Override
    public SortField convert(@NonNull String source) {
        return SortField.fromString(source);
    }
}
