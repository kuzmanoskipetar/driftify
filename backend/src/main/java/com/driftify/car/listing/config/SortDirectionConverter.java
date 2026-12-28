package com.driftify.car.listing.config;

import com.driftify.car.listing.exception.InvalidSortDirectionException;
import org.springframework.data.domain.Sort;
import org.springframework.core.convert.converter.Converter;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;

@Component
public class SortDirectionConverter implements Converter<String, Sort.Direction> {

    @Override
    public Sort.Direction convert(@NonNull String source) {
        String trimmed = source.trim();

        try {
            return Sort.Direction.fromString(trimmed);
        } catch (IllegalArgumentException ex) {
            throw new InvalidSortDirectionException(
                    "Unknown direction: " + trimmed
                            + ". Direction must be ASC or DESC."
            );
        }
    }
}
