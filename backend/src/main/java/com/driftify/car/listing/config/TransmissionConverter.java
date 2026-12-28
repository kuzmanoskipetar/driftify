package com.driftify.car.listing.config;

import com.driftify.car.listing.model.enumeration.Transmission;
import org.springframework.core.convert.converter.Converter;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;

@Component
public class TransmissionConverter implements Converter<String, Transmission> {

    @Override
    public Transmission convert(@NonNull String source) {
        return Transmission.fromString(source);
    }
}
