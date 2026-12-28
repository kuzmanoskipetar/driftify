package com.driftify.car.listing.model.enumeration;

import com.driftify.car.listing.exception.InvalidFuelTypeException;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public enum FuelType {

    PETROL("petrol"),
    DIESEL("diesel"),
    ELECTRIC("electric"),
    HYBRID("hybrid"),
    HYDROGEN("hydrogen"),
    LPG("lpg"),
    CNG("cng");

    private static final Map<String, FuelType> LOOKUP = Arrays.stream(values())
            .collect(Collectors.toUnmodifiableMap(
                    type -> type.getApiValue().toLowerCase(Locale.ROOT),
                    type -> type
            ));

    private final String apiValue;

    FuelType(String apiValue) {
        this.apiValue = apiValue;
    }

    @JsonCreator
    public static FuelType fromString(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        String trimmed = value.trim();

        return Optional.ofNullable(LOOKUP.get(trimmed.toLowerCase(Locale.ROOT)))
                .orElseThrow(() ->
                        new InvalidFuelTypeException("Unknown fuel type: " + trimmed
                                + ". Supported values are: "
                                + Arrays.stream(values())
                                .map(FuelType::getApiValue)
                                .collect(Collectors.joining(", ")))
                );
    }

    @JsonValue
    public String getApiValue() {
        return apiValue;
    }
}
