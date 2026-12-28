package com.driftify.car.listing.model.enumeration;

import com.driftify.car.listing.exception.InvalidTransmissionException;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public enum Transmission {

    MANUAL("manual"),
    AUTOMATIC("automatic"),
    SEMI_AUTOMATIC("semi_automatic"),
    CVT("cvt"),
    DUAL_CLUTCH("dual_clutch");

    private static final Map<String, Transmission> LOOKUP = Arrays.stream(values())
            .collect(Collectors.toUnmodifiableMap(
                    type -> type.getApiValue().toLowerCase(Locale.ROOT),
                    type -> type
            ));

    private final String apiValue;

    Transmission(String apiValue) {
        this.apiValue = apiValue;
    }

    @JsonCreator
    public static Transmission fromString(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        String trimmed = value.trim();

        return Optional.ofNullable(LOOKUP.get(trimmed.toLowerCase(Locale.ROOT)))
                .orElseThrow(() ->
                        new InvalidTransmissionException(
                                "Unknown transmission type: " + trimmed
                                        + ". Supported values are: "
                                        + Arrays.stream(values())
                                        .map(Transmission::getApiValue)
                                        .collect(Collectors.joining(", "))
                        ));
    }

    @JsonValue
    public String getApiValue() {
        return apiValue;
    }
}
