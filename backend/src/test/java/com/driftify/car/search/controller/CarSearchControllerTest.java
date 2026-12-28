package com.driftify.car.search.controller;

import com.driftify.auth.security.filter.JwtFilter;
import com.driftify.car.listing.dto.CarResponseDTO;
import com.driftify.car.search.dto.CarSearchRequestDTO;
import com.driftify.car.listing.model.enumeration.FuelType;
import com.driftify.car.listing.model.enumeration.Transmission;
import com.driftify.car.search.service.CarSearchService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
        controllers = CarSearchController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = JwtFilter.class
        )
)
@AutoConfigureMockMvc(addFilters = false)
@Import(CarSearchControllerTest.TestConfig.class)
class CarSearchControllerTest {

    private static final Long CAR_ID = 10L;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CarSearchService carSearchService;

    @Test
    void shouldBindSearchFiltersAndBuildSqlPageable() throws Exception {
        CarResponseDTO response = createCarResponse();
        Page<CarResponseDTO> resultPage = new PageImpl<>(List.of(response));

        when(carSearchService.searchCars(any(CarSearchRequestDTO.class), any(Pageable.class)))
                .thenReturn(resultPage);

        mockMvc.perform(get("/cars/search")
                        .param("location", "Munich")
                        .param("startDate", "2099-06-01")
                        .param("endDate", "2099-06-03")
                        .param("brand", "BMW")
                        .param("model", "M3")
                        .param("category", "Sedan")
                        .param("fuelType", "petrol")
                        .param("transmission", "automatic")
                        .param("minSeatingCapacity", "4")
                        .param("minPrice", "50.00")
                        .param("maxPrice", "150.00")
                        .param("page", "1")
                        .param("size", "5")
                        .param("sortBy", "daily_rate")
                        .param("direction", "asc"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.content[0].id").value(CAR_ID))
                .andExpect(jsonPath("$.content[0].brand").value("BMW"))
                .andExpect(jsonPath("$.content[0].model").value("M3"));

        ArgumentCaptor<CarSearchRequestDTO> searchCaptor = ArgumentCaptor.forClass(CarSearchRequestDTO.class);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);

        verify(carSearchService).searchCars(searchCaptor.capture(), pageableCaptor.capture());

        CarSearchRequestDTO capturedSearch = searchCaptor.getValue();
        Pageable capturedPageable = pageableCaptor.getValue();

        assertAll(
                () -> assertEquals(
                        "Munich",
                        capturedSearch.getLocation()
                ),
                () -> assertEquals(
                        LocalDate.of(2099, 6, 1),
                        capturedSearch.getStartDate()
                ),
                () -> assertEquals(
                        LocalDate.of(2099, 6, 3),
                        capturedSearch.getEndDate()
                ),
                () -> assertEquals(
                        "BMW",
                        capturedSearch.getBrand()
                ),
                () -> assertEquals(
                        "M3",
                        capturedSearch.getModel()
                ),
                () -> assertEquals(
                        "Sedan",
                        capturedSearch.getCategory()
                ),
                () -> assertEquals(
                        FuelType.PETROL,
                        capturedSearch.getFuelType()
                ),
                () -> assertEquals(
                        Transmission.AUTOMATIC,
                        capturedSearch.getTransmission()
                ),
                () -> assertEquals(
                        4,
                        capturedSearch.getMinSeatingCapacity()
                ),
                () -> assertEquals(
                        new BigDecimal("50.00"),
                        capturedSearch.getMinPrice()
                ),
                () -> assertEquals(
                        new BigDecimal("150.00"),
                        capturedSearch.getMaxPrice()
                ),
                () -> assertEquals(
                        1,
                        capturedPageable.getPageNumber()
                ),
                () -> assertEquals(
                        5,
                        capturedPageable.getPageSize()
                )
        );

        Sort.Order dailyRateOrder = capturedPageable.getSort().getOrderFor("daily_rate");

        assertNotNull(dailyRateOrder);
        assertEquals(Sort.Direction.ASC, dailyRateOrder.getDirection());
    }

    @Test
    void shouldUseDefaultSearchPaginationAndSorting() throws Exception {
        when(carSearchService.searchCars(any(CarSearchRequestDTO.class), any(Pageable.class)))
                .thenReturn(Page.empty());

        mockMvc.perform(get("/cars/search"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);

        verify(carSearchService).searchCars(any(CarSearchRequestDTO.class), pageableCaptor.capture());

        Pageable capturedPageable = pageableCaptor.getValue();

        assertAll(
                () -> assertEquals(
                        0,
                        capturedPageable.getPageNumber()
                ),
                () -> assertEquals(
                        10,
                        capturedPageable.getPageSize()
                )
        );

        Sort.Order averageRatingOrder = capturedPageable.getSort().getOrderFor("average_rating");

        assertNotNull(averageRatingOrder);
        assertEquals(
                Sort.Direction.DESC,
                averageRatingOrder.getDirection()
        );
    }

    @Test
    void shouldRejectSearchWhenOnlyStartDateIsProvided() throws Exception {
        mockMvc.perform(get("/cars/search")
                        .param("startDate", "2099-06-01"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(330))
                .andExpect(jsonPath("$.businessErrorDescription").value("Validation failed"))
                .andExpect(jsonPath(
                        "$.validationErrors",
                        hasItem("endDate: Start date and end date must be provided together.")
                ));

        verifyNoInteractions(carSearchService);
    }

    @Test
    void shouldRejectSearchWhenEndDateIsNotAfterStartDate() throws Exception {
        mockMvc.perform(get("/cars/search")
                        .param("startDate", "2099-06-01")
                        .param("endDate", "2099-06-01"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(330))
                .andExpect(jsonPath("$.businessErrorDescription").value("Validation failed"))
                .andExpect(jsonPath(
                        "$.validationErrors",
                        hasItem("endDate: End date must be after start date.")
                ));

        verifyNoInteractions(carSearchService);
    }

    @Test
    void shouldRejectSearchWhenMinimumPriceExceedsMaximumPrice() throws Exception {
        mockMvc.perform(get("/cars/search")
                        .param("minPrice", "200.00")
                        .param("maxPrice", "100.00"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(330))
                .andExpect(jsonPath("$.businessErrorDescription").value("Validation failed"))
                .andExpect(jsonPath(
                        "$.validationErrors",
                        hasItem("maxPrice: Minimum price cannot exceed maximum price")
                ));

        verifyNoInteractions(carSearchService);
    }

    @Test
    void shouldRejectUnknownFuelType() throws Exception {
        mockMvc.perform(get("/cars/search")
                        .param("fuelType", "diesl"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(332))
                .andExpect(jsonPath("$.businessErrorDescription").value("Invalid fuel type provided"))
                .andExpect(jsonPath("$.error").value(
                        "Unknown fuel type: diesl. Supported values are: " +
                                "petrol, diesel, electric, hybrid, hydrogen, lpg, cng"
                ));

        verifyNoInteractions(carSearchService);
    }

    private CarResponseDTO createCarResponse() {
        return CarResponseDTO.builder()
                .id(CAR_ID)
                .ownerId(1L)
                .brand("BMW")
                .model("M3")
                .category("Sedan")
                .fuelType("petrol")
                .transmission("automatic")
                .dailyRate(new BigDecimal("100.00"))
                .build();
    }

    @TestConfiguration
    static class TestConfig {

        @Bean
        Clock clock() {
            return Clock.fixed(
                    Instant.parse("2026-09-29T10:15:30Z"),
                    ZoneId.of("Europe/Skopje")
            );
        }
    }
}
