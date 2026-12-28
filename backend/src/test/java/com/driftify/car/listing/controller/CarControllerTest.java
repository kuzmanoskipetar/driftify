package com.driftify.car.listing.controller;

import com.driftify.auth.security.filter.JwtFilter;
import com.driftify.user.model.User;
import com.driftify.car.listing.dto.AddressDTO;
import com.driftify.car.listing.dto.CarRequestDTO;
import com.driftify.car.listing.dto.CarResponseDTO;
import com.driftify.car.listing.dto.CarUpdateDTO;
import com.driftify.car.listing.service.CarService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = CarController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = JwtFilter.class
        )
)
@AutoConfigureMockMvc(addFilters = false)
class CarControllerTest {

    private static final Long OWNER_ID = 1L;
    private static final Long CAR_ID = 10L;
    private static final String PRIMARY_IMAGE_URL = "https://res.cloudinary.com/test/image/upload/primary-image.jpg";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CarService carService;

    @BeforeEach
    void setUpAuthentication() {
        User authenticatedOwner = User.builder()
                .id(OWNER_ID)
                .username("drift_owner")
                .roles(List.of())
                .build();

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        authenticatedOwner,
                        null,
                        authenticatedOwner.getAuthorities()
                );

        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldCreateCarFromValidRequest() throws Exception {
        CarResponseDTO response = createCarResponse();

        when(carService.createCar(eq(OWNER_ID), any(CarRequestDTO.class)))
                .thenReturn(response);

        mockMvc.perform(post("/cars")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "brand": "BMW",
                                  "model": "M3",
                                  "category": "Sedan",
                                  "mileage": 45000,
                                  "seatingCapacity": 5,
                                  "firstRegistration": "2025-05-15",
                                  "numberOfDoors": 4,
                                  "fuelType": "petrol",
                                  "transmission": "automatic",
                                  "fuelConsumption": 8.5,
                                  "dailyRate": 100.00,
                                  "description": "Performance sedan",
                                  "additionalFeatures": {
                                    "airConditioning": true
                                  },
                                  "location": {
                                    "country": "Germany",
                                    "city": "Munich",
                                    "street": "Main Street",
                                    "number": "10",
                                    "postalCode": "80331"
                                  }
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string(
                        HttpHeaders.LOCATION,
                        "http://localhost/cars/" + CAR_ID
                ))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(CAR_ID))
                .andExpect(jsonPath("$.ownerId").value(OWNER_ID))
                .andExpect(jsonPath("$.brand").value("BMW"))
                .andExpect(jsonPath("$.model").value("M3"))
                .andExpect(jsonPath("$.dailyRate").value(100.00))
                .andExpect(jsonPath("$.location.city").value("Munich"));

        ArgumentCaptor<CarRequestDTO> requestCaptor = ArgumentCaptor.forClass(CarRequestDTO.class);

        verify(carService).createCar(eq(OWNER_ID), requestCaptor.capture());

        CarRequestDTO capturedRequest = requestCaptor.getValue();

        assertAll(
                () -> assertEquals("BMW", capturedRequest.getBrand()),
                () -> assertEquals("M3", capturedRequest.getModel()),
                () -> assertEquals(45000, capturedRequest.getMileage()),
                () -> assertEquals(
                        new BigDecimal("100.00"),
                        capturedRequest.getDailyRate()
                ),
                () -> assertEquals(
                        "Munich",
                        capturedRequest.getLocation().getCity()
                )
        );
    }

    @Test
    void shouldRejectCarCreationWithNegativeMileage() throws Exception {
        mockMvc.perform(post("/cars")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "brand": "BMW",
                                  "model": "M3",
                                  "category": "Sedan",
                                  "mileage": -1,
                                  "seatingCapacity": 5,
                                  "firstRegistration": "2025-05-15",
                                  "numberOfDoors": 4,
                                  "fuelType": "petrol",
                                  "transmission": "automatic",
                                  "fuelConsumption": 8.5,
                                  "dailyRate": 100.00,
                                  "additionalFeatures": {},
                                  "location": {
                                    "country": "Germany",
                                    "city": "Munich"
                                  }
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(330))
                .andExpect(jsonPath("$.businessErrorDescription").value("Validation failed"))
                .andExpect(jsonPath(
                        "$.validationErrors",
                        hasItem("mileage: Mileage cannot be negative")
                ));

        verifyNoInteractions(carService);
    }

    @Test
    void shouldDeleteOwnedCar() throws Exception {
        mockMvc.perform(delete("/cars/{carId}", CAR_ID))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(carService).deleteCar(OWNER_ID, CAR_ID);
    }

    @Test
    void shouldReturnCarById() throws Exception {
        CarResponseDTO response = createCarResponse();

        when(carService.getCarById(CAR_ID))
                .thenReturn(response);

        mockMvc.perform(get("/cars/{carId}", CAR_ID))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(CAR_ID))
                .andExpect(jsonPath("$.brand").value("BMW"))
                .andExpect(jsonPath("$.model").value("M3"))
                .andExpect(jsonPath("$.primaryImageId").value(50))
                .andExpect(jsonPath("$.primaryImageUrl").value(PRIMARY_IMAGE_URL));

        verify(carService).getCarById(CAR_ID);
    }

    @Test
    void shouldBuildPageableFromQueryParameters() throws Exception {
        CarResponseDTO response = createCarResponse();
        Page<CarResponseDTO> page = new PageImpl<>(List.of(response));

        when(carService.getAllCars(any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/cars")
                        .param("page", "1")
                        .param("size", "5")
                        .param("sortBy", "daily_rate")
                        .param("direction", "asc"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.content[0].id").value(CAR_ID))
                .andExpect(jsonPath("$.content[0].brand").value("BMW"));

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);

        verify(carService).getAllCars(pageableCaptor.capture());

        Pageable capturedPageable = pageableCaptor.getValue();
        Sort.Order dailyRateOrder = capturedPageable.getSort().getOrderFor("dailyRate");

        assertAll(
                () -> assertEquals(1, capturedPageable.getPageNumber()),
                () -> assertEquals(5, capturedPageable.getPageSize())
        );

        assertNotNull(dailyRateOrder);
        assertEquals("dailyRate", dailyRateOrder.getProperty());

        assertEquals(Sort.Direction.ASC, dailyRateOrder.getDirection());
    }

    @Test
    void shouldRejectNegativePageNumber() throws Exception {
        mockMvc.perform(get("/cars")
                        .param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(330))
                .andExpect(jsonPath("$.businessErrorDescription").value("Validation failed"))
                .andExpect(jsonPath("$.validationErrors[0]").value(
                        "page: Page must be zero or greater"
                ));

        verifyNoInteractions(carService);
    }

    @Test
    void shouldRejectUnknownSortField() throws Exception {
        mockMvc.perform(get("/cars")
                        .param("sortBy", "unknown_field"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(313))
                .andExpect(jsonPath("$.businessErrorDescription").value(
                        "Invalid sort field provided"
                ))
                .andExpect(jsonPath("$.error").value(
                        "Unknown sort field: unknown_field. Supported values are: " +
                                "created_at, first_registration, fuel_consumption, " +
                                "daily_rate, mileage, average_rating"
                ));

        verifyNoInteractions(carService);
    }

    @Test
    void shouldUpdateCarFromValidPatchRequest() throws Exception {
        CarResponseDTO response = createCarResponse();
        response.setMileage(50000);
        response.setDailyRate(new BigDecimal("110.00"));

        when(carService.updateCar(eq(CAR_ID), eq(OWNER_ID), any(CarUpdateDTO.class)))
                .thenReturn(response);

        mockMvc.perform(patch("/cars/{carId}", CAR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "mileage": 50000,
                                  "dailyRate": 110.00
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(CAR_ID))
                .andExpect(jsonPath("$.mileage").value(50000))
                .andExpect(jsonPath("$.dailyRate").value(110.00));

        ArgumentCaptor<CarUpdateDTO> updateCaptor = ArgumentCaptor.forClass(CarUpdateDTO.class);

        verify(carService).updateCar(eq(CAR_ID), eq(OWNER_ID), updateCaptor.capture());

        CarUpdateDTO capturedUpdate = updateCaptor.getValue();

        assertAll(
                () -> assertEquals(50000, capturedUpdate.getMileage()),
                () -> assertEquals(
                        new BigDecimal("110.00"),
                        capturedUpdate.getDailyRate()
                )
        );
    }

    @Test
    void shouldRejectBlankBrandInPatchRequest() throws Exception {
        mockMvc.perform(patch("/cars/{carId}", CAR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "brand": "   "
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(330))
                .andExpect(jsonPath("$.businessErrorDescription").value("Validation failed"))
                .andExpect(jsonPath(
                        "$.validationErrors",
                        hasItem("brand: Brand must not be blank")
                ));

        verifyNoInteractions(carService);
    }

    private CarResponseDTO createCarResponse() {
        return CarResponseDTO.builder()
                .id(CAR_ID)
                .ownerId(OWNER_ID)
                .brand("BMW")
                .model("M3")
                .category("Sedan")
                .mileage(45000)
                .seatingCapacity(5)
                .firstRegistration(LocalDate.of(2025, 5, 15))
                .numberOfDoors(4)
                .fuelType("petrol")
                .transmission("automatic")
                .fuelConsumption(8.5)
                .dailyRate(new BigDecimal("100.00"))
                .description("Performance sedan")
                .additionalFeatures(Map.of(
                        "airConditioning",
                        true
                ))
                .location(
                        AddressDTO.builder()
                                .country("Germany")
                                .city("Munich")
                                .street("Main Street")
                                .number("10")
                                .postalCode("80331")
                                .build()
                )
                .averageRating(4.8)
                .reviewCount(10L)
                .primaryImageId(50L)
                .primaryImageUrl(PRIMARY_IMAGE_URL)
                .build();
    }
}
