package com.driftify.model.enumeration;

import com.driftify.exception.InvalidSortFieldException;

import java.util.Arrays;

public enum SortField {
    CREATED_AT("createdAt", "created_at"),
    FIRST_REGISTRATION("firstRegistration", "first_registration"),
    FUEL_CONSUMPTION("fuelConsumption", "fuel_consumption"),
    DAILY_RATE("dailyRate", "daily_rate"),
    MILEAGE("mileage", "mileage"),
    AVERAGE_RATING("averageRating", "average_rating");

    private final String jpaName;
    private final String sqlName;

    SortField(String jpaName, String sqlName) {
        this.jpaName = jpaName;
        this.sqlName = sqlName;
    }

    public String getJpaName() {
        return jpaName;
    }

    public String getSqlName() {
        return sqlName;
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
