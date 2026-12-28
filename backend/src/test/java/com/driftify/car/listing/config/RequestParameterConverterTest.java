package com.driftify.car.listing.config;

import com.driftify.car.listing.exception.InvalidFuelTypeException;
import com.driftify.car.listing.exception.InvalidSortDirectionException;
import com.driftify.car.listing.exception.InvalidSortFieldException;
import com.driftify.car.listing.exception.InvalidTransmissionException;
import com.driftify.car.listing.model.enumeration.FuelType;
import com.driftify.car.listing.model.enumeration.SortField;
import com.driftify.car.listing.model.enumeration.Transmission;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

import static org.junit.jupiter.api.Assertions.*;

class RequestParameterConverterTest {

    private final FuelTypeConverter fuelTypeConverter = new FuelTypeConverter();
    private final TransmissionConverter transmissionConverter = new TransmissionConverter();
    private final SortFieldConverter sortFieldConverter = new SortFieldConverter();
    private final SortDirectionConverter sortDirectionConverter = new SortDirectionConverter();

    @Test
    void shouldConvertFuelTypeIgnoringCaseAndWhitespace() {
        FuelType fuelType = fuelTypeConverter.convert("  DiEsEl  ");

        assertEquals(FuelType.DIESEL, fuelType);
    }

    @Test
    void shouldReturnNullForBlankFuelType() {
        FuelType fuelType = fuelTypeConverter.convert("   ");

        assertNull(fuelType);
    }

    @Test
    void shouldRejectUnknownFuelType() {
        InvalidFuelTypeException exception = assertThrows(
                InvalidFuelTypeException.class,
                () -> fuelTypeConverter.convert("diesl")
        );

        assertEquals(
                "Unknown fuel type: diesl. Supported values are: " +
                        "petrol, diesel, electric, hybrid, hydrogen, lpg, cng",
                exception.getMessage()
        );
    }

    @Test
    void shouldConvertTransmissionIgnoringCaseAndWhitespace() {
        Transmission transmission = transmissionConverter.convert("  SeMi_AuToMaTiC  ");

        assertEquals(Transmission.SEMI_AUTOMATIC, transmission);
    }

    @Test
    void shouldReturnNullForBlankTransmission() {
        Transmission transmission = transmissionConverter.convert("   ");

        assertNull(transmission);
    }

    @Test
    void shouldRejectUnknownTransmission() {
        InvalidTransmissionException exception = assertThrows(
                InvalidTransmissionException.class,
                () -> transmissionConverter.convert("automaticc")
        );

        assertEquals(
                "Unknown transmission type: automaticc. Supported values are: " +
                        "manual, automatic, semi_automatic, cvt, dual_clutch",
                exception.getMessage()
        );
    }

    @Test
    void shouldConvertSortFieldFromSqlAndJpaNames() {
        SortField sqlSortField = sortFieldConverter.convert("  daily_rate  ");
        SortField jpaSortField = sortFieldConverter.convert("  averageRating  ");

        assertAll(
                () -> assertEquals(SortField.DAILY_RATE, sqlSortField),
                () -> assertEquals(SortField.AVERAGE_RATING, jpaSortField)
        );
    }

    @Test
    void shouldReturnNullForBlankSortField() {
        SortField sortField = sortFieldConverter.convert("   ");

        assertNull(sortField);
    }

    @Test
    void shouldRejectUnknownSortField() {
        InvalidSortFieldException exception = assertThrows(
                InvalidSortFieldException.class,
                () -> sortFieldConverter.convert("price")
        );

        assertEquals(
                "Unknown sort field: price. Supported values are: " +
                        "created_at, first_registration, fuel_consumption, daily_rate, mileage, average_rating",
                exception.getMessage()
        );
    }

    @Test
    void shouldConvertSortDirectionIgnoringCaseAndWhitespace() {
        Sort.Direction ascending = sortDirectionConverter.convert("  asc  ");
        Sort.Direction descending = sortDirectionConverter.convert("  DeSc  ");

        assertAll(
                () -> assertEquals(Sort.Direction.ASC, ascending),
                () -> assertEquals(Sort.Direction.DESC, descending)
        );
    }

    @Test
    void shouldRejectUnknownSortDirection() {
        InvalidSortDirectionException exception = assertThrows(
                InvalidSortDirectionException.class,
                () -> sortDirectionConverter.convert("ascending")
        );

        assertEquals(
                "Unknown direction: ascending. Direction must be ASC or DESC.",
                exception.getMessage()
        );
    }
}
