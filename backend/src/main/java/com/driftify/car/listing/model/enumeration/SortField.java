package com.driftify.car.listing.model.enumeration;

import com.driftify.car.listing.exception.InvalidSortFieldException;
import lombok.Getter;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Getter
public enum SortField {
    CREATED_AT("createdAt", "created_at"),
    FIRST_REGISTRATION("firstRegistration", "first_registration"),
    FUEL_CONSUMPTION("fuelConsumption", "fuel_consumption"),
    DAILY_RATE("dailyRate", "daily_rate"),
    MILEAGE("mileage", "mileage"),
    AVERAGE_RATING("averageRating", "average_rating");

    private static final Map<String, SortField> LOOKUP =
            Arrays.stream(values())
                    .flatMap(SortField::supportedNames)
                    .collect(Collectors.toUnmodifiableMap(
                            Map.Entry::getKey,
                            Map.Entry::getValue
                    ));

    private final String jpaName;
    private final String sqlName;

    SortField(String jpaName, String sqlName) {
        this.jpaName = jpaName;
        this.sqlName = sqlName;
    }

    public static SortField fromString(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        String trimmed = value.trim();

        return Optional.ofNullable(LOOKUP.get(trimmed.toLowerCase(Locale.ROOT)))
                .orElseThrow(() ->
                        new InvalidSortFieldException(
                                "Unknown sort field: " + trimmed
                                        + ". Supported values are: "
                                        + Arrays.stream(values())
                                        .map(SortField::getSqlName)
                                        .collect(Collectors.joining(", "))
                        ));
    }

    private static Stream<Map.Entry<String, SortField>> supportedNames(SortField field) {
        return Stream.of(field.jpaName, field.sqlName)
                .map(name -> name.toLowerCase(Locale.ROOT))
                .distinct()
                .map(name -> Map.entry(name, field));
    }
}
