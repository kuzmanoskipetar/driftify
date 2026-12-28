package com.driftify.util;

import com.driftify.car.listing.model.enumeration.SortField;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static org.junit.jupiter.api.Assertions.*;

class PageableFactoryTest {

    @ParameterizedTest
    @EnumSource(SortField.class)
    void shouldBuildJpaPageableUsingEntityPropertyName(SortField sortField) {
        Pageable pageable = PageableFactory.jpa(
                2,
                15,
                sortField,
                Sort.Direction.ASC
        );

        Sort.Order order = pageable.getSort()
                .getOrderFor(sortField.getJpaName());

        assertNotNull(order);

        assertAll(
                () -> assertEquals(2, pageable.getPageNumber()),
                () -> assertEquals(15, pageable.getPageSize()),
                () -> assertEquals(sortField.getJpaName(), order.getProperty()),
                () -> assertEquals(Sort.Direction.ASC, order.getDirection())
        );
    }

    @ParameterizedTest
    @EnumSource(SortField.class)
    void shouldBuildSqlPageableUsingDatabaseColumnName(SortField sortField) {
        Pageable pageable = PageableFactory.sql(
                3,
                20,
                sortField,
                Sort.Direction.DESC
        );

        Sort.Order order = pageable.getSort()
                .getOrderFor(sortField.getSqlName());

        assertNotNull(order);

        assertAll(
                () -> assertEquals(3, pageable.getPageNumber()),
                () -> assertEquals(20, pageable.getPageSize()),
                () -> assertEquals(sortField.getSqlName(), order.getProperty()),
                () -> assertEquals(Sort.Direction.DESC, order.getDirection())
        );
    }
}
