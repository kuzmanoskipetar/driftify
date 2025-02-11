package com.driftify.model.enumeration;

import com.driftify.exception.InvalidSortFieldException;

import java.util.Arrays;

public enum SortField {
    CREATED_AT("createdAt"),
    FIRST_REGISTRATION("firstRegistration"),
    FUEL_CONSUMPTION("fuelConsumption"),
    DAILY_RATE("dailyRate"),
    MILEAGE("mileage");

    private final String fieldName;

    SortField(String fieldName) {
        this.fieldName = fieldName;
    }

    public String getFieldName() {
        return fieldName;
    }

    public static SortField fromString(String value) {
        try {
            return valueOf(value.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidSortFieldException("Invalid sort field. Must be one of: " +
                    Arrays.toString(values()));
        }
    }
}
