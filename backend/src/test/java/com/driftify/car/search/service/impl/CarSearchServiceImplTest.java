package com.driftify.car.search.service.impl;

import com.driftify.car.listing.mapper.CarResponseMapper;
import com.driftify.car.listing.model.Car;
import com.driftify.car.listing.dto.CarResponseDTO;
import com.driftify.car.search.dto.CarSearchRequestDTO;
import com.driftify.car.listing.model.enumeration.FuelType;
import com.driftify.car.listing.model.enumeration.Transmission;
import com.driftify.car.search.repository.CarSearchRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CarSearchServiceImplTest {

    private static final LocalDate START_DATE = LocalDate.of(2099, 6, 1);
    private static final LocalDate END_DATE = LocalDate.of(2099, 6, 5);

    private static final BigDecimal MIN_PRICE = new BigDecimal("50.00");
    private static final BigDecimal MAX_PRICE = new BigDecimal("150.00");

    @Mock
    private CarSearchRepository carSearchRepository;

    @Mock
    private CarResponseMapper carResponseMapper;

    private CarSearchServiceImpl carSearchService;

    @BeforeEach
    void setUp() {
        carSearchService = new CarSearchServiceImpl(carSearchRepository, carResponseMapper);
    }

    @Test
    void shouldSearchCarsUsingEveryProvidedFilter() {
        CarSearchRequestDTO searchRequest = CarSearchRequestDTO.builder()
                .location("Munich")
                .startDate(START_DATE)
                .endDate(END_DATE)
                .brand("BMW")
                .model("M3")
                .category("Sedan")
                .fuelType(FuelType.PETROL)
                .transmission(Transmission.AUTOMATIC)
                .minSeatingCapacity(4)
                .minPrice(MIN_PRICE)
                .maxPrice(MAX_PRICE)
                .build();

        Pageable pageable = PageRequest.of(1, 10);

        Page<Car> cars = new PageImpl<>(
                List.of(Car.builder()
                        .id(10L)
                        .build()
                ),
                pageable,
                11
        );

        Page<CarResponseDTO> expectedResponse = new PageImpl<>(
                List.of(CarResponseDTO.builder()
                        .id(10L)
                        .build()
                ),
                pageable,
                11
        );

        when(carSearchRepository.searchCars(
                "Munich",
                START_DATE,
                END_DATE,
                "BMW",
                "M3",
                "Sedan",
                "PETROL",
                "AUTOMATIC",
                4,
                MIN_PRICE,
                MAX_PRICE,
                pageable
        ))
                .thenReturn(cars);

        when(carResponseMapper.toResponse(cars))
                .thenReturn(expectedResponse);

        Page<CarResponseDTO> actualResponse = carSearchService.searchCars(searchRequest, pageable);

        assertSame(expectedResponse, actualResponse);

        verify(carSearchRepository).searchCars(
                "Munich",
                START_DATE,
                END_DATE,
                "BMW",
                "M3",
                "Sedan",
                "PETROL",
                "AUTOMATIC",
                4,
                MIN_PRICE,
                MAX_PRICE,
                pageable
        );

        verify(carResponseMapper).toResponse(cars);
    }

    @Test
    void shouldSearchCarsWithoutOptionalFilters() {
        CarSearchRequestDTO searchRequest = CarSearchRequestDTO.builder()
                .build();

        Pageable pageable = PageRequest.of(0, 10);

        Page<Car> cars = Page.empty(pageable);
        Page<CarResponseDTO> expectedResponse = Page.empty(pageable);

        when(carSearchRepository.searchCars(
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                pageable
        ))
                .thenReturn(cars);

        when(carResponseMapper.toResponse(cars))
                .thenReturn(expectedResponse);

        Page<CarResponseDTO> actualResponse = carSearchService.searchCars(searchRequest, pageable);

        assertSame(expectedResponse, actualResponse);

        verify(carSearchRepository).searchCars(
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                pageable
        );

        verify(carResponseMapper).toResponse(cars);
    }
}
