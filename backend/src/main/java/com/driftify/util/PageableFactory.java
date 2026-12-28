package com.driftify.util;

import com.driftify.car.listing.model.enumeration.SortField;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public final class PageableFactory {

    private PageableFactory() {
    }

    public static Pageable jpa(int page, int size, SortField sortField, Sort.Direction direction) {
        return PageRequest.of(
                page, size, Sort.by(direction, sortField.getJpaName())
        );
    }

    public static Pageable sql(int page, int size, SortField sortField, Sort.Direction direction) {
        return PageRequest.of(
                page, size, Sort.by(direction, sortField.getSqlName())
        );
    }
}
