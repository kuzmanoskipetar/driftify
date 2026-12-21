package com.driftify.car.availability.controller;

import com.driftify.auth.security.filter.JwtFilter;
import com.driftify.user.model.User;
import com.driftify.car.availability.dto.CarAvailabilityBlockResponseDTO;
import com.driftify.car.availability.dto.CarAvailabilityConflictPreviewResponseDTO;
import com.driftify.car.availability.dto.CarAvailabilityRequestDTO;
import com.driftify.car.availability.dto.CarAvailabilityResponseDTO;
import com.driftify.car.availability.dto.AvailabilityConflictRentalResponseDTO;
import com.driftify.car.availability.model.enumeration.UnavailabilityReason;
import com.driftify.car.availability.service.CarAvailabilityService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
        controllers = CarAvailabilityController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = JwtFilter.class
        )
)
@AutoConfigureMockMvc(addFilters = false)
class CarAvailabilityControllerTest {

    private static final Long OWNER_ID = 1L;
    private static final Long CAR_ID = 10L;

    private static final LocalDate START_DATE = LocalDate.of(2099, 6, 1);

    private static final LocalDate END_DATE = LocalDate.of(2099, 6, 3);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CarAvailabilityService availabilityService;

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
    void shouldPreviewAvailabilityConflictsFromValidRequest() throws Exception {
        CarAvailabilityConflictPreviewResponseDTO response =
                CarAvailabilityConflictPreviewResponseDTO.builder()
                        .carId(CAR_ID)
                        .startDate(START_DATE)
                        .endDate(END_DATE)
                        .affectedPendingRequestCount(2L)
                        .build();

        when(availabilityService.previewBlockConflicts(
                eq(CAR_ID),
                eq(OWNER_ID),
                any(CarAvailabilityRequestDTO.class)
        ))
                .thenReturn(response);

        mockMvc.perform(post("/cars/{carId}/availability/block/preview", CAR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startDate": "2099-06-01",
                                  "endDate": "2099-06-03",
                                  "reason": "MAINTENANCE"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.carId").value(CAR_ID))
                .andExpect(jsonPath("$.startDate").value("2099-06-01"))
                .andExpect(jsonPath("$.endDate").value("2099-06-03"))
                .andExpect(jsonPath("$.affectedPendingRequestCount").value(2));

        ArgumentCaptor<CarAvailabilityRequestDTO> requestCaptor = ArgumentCaptor.forClass(CarAvailabilityRequestDTO.class);

        verify(availabilityService).previewBlockConflicts(
                eq(CAR_ID),
                eq(OWNER_ID),
                requestCaptor.capture()
        );

        CarAvailabilityRequestDTO capturedRequest = requestCaptor.getValue();

        assertAll(
                () -> assertEquals(START_DATE, capturedRequest.getStartDate()),
                () -> assertEquals(END_DATE, capturedRequest.getEndDate()),
                () -> assertEquals(
                        UnavailabilityReason.MAINTENANCE,
                        capturedRequest.getReason()
                )
        );
    }

    @Test
    void shouldReturnPaginatedAffectedPendingRequests() throws Exception {
        AvailabilityConflictRentalResponseDTO affectedRental = AvailabilityConflictRentalResponseDTO.builder()
                .rentalId(100L)
                .renterId(20L)
                .renterName("John Doe")
                .renterProfilePictureUrl("https://example.com/profile.jpg")
                .startDate(START_DATE)
                .endDate(END_DATE)
                .totalDays(2L)
                .totalPrice(new BigDecimal("200.00"))
                .build();

        PageImpl<AvailabilityConflictRentalResponseDTO> response = new PageImpl<>(
                List.of(affectedRental),
                PageRequest.of(1, 5),
                6
        );

        when(availabilityService.getBlockConflictDetails(
                eq(CAR_ID),
                eq(OWNER_ID),
                any(CarAvailabilityRequestDTO.class),
                eq(1),
                eq(5)
        ))
                .thenReturn(response);

        mockMvc.perform(post("/cars/{carId}/availability/block/preview/requests", CAR_ID)
                        .param("page", "1")
                        .param("size", "5")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startDate": "2099-06-01",
                                  "endDate": "2099-06-03",
                                  "reason": "MAINTENANCE"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.content[0].rentalId").value(100))
                .andExpect(jsonPath("$.content[0].renterId").value(20))
                .andExpect(jsonPath("$.content[0].renterName").value("John Doe"))
                .andExpect(jsonPath("$.content[0].renterProfilePictureUrl").value("https://example.com/profile.jpg"))
                .andExpect(jsonPath("$.content[0].startDate").value("2099-06-01"))
                .andExpect(jsonPath("$.content[0].endDate").value("2099-06-03"))
                .andExpect(jsonPath("$.content[0].totalDays").value(2))
                .andExpect(jsonPath("$.content[0].totalPrice").value(200.00))
                .andExpect(jsonPath("$.page.number").value(1))
                .andExpect(jsonPath("$.page.size").value(5))
                .andExpect(jsonPath("$.page.totalElements").value(6));

        ArgumentCaptor<CarAvailabilityRequestDTO> requestCaptor = ArgumentCaptor.forClass(CarAvailabilityRequestDTO.class);

        verify(availabilityService).getBlockConflictDetails(
                eq(CAR_ID),
                eq(OWNER_ID),
                requestCaptor.capture(),
                eq(1),
                eq(5)
        );

        CarAvailabilityRequestDTO capturedRequest = requestCaptor.getValue();

        assertAll(
                () -> assertEquals(START_DATE, capturedRequest.getStartDate()),
                () -> assertEquals(END_DATE, capturedRequest.getEndDate()),
                () -> assertEquals(UnavailabilityReason.MAINTENANCE, capturedRequest.getReason())
        );
    }

    @Test
    void shouldBlockCarDatesFromValidRequest() throws Exception {
        CarAvailabilityBlockResponseDTO response = CarAvailabilityBlockResponseDTO.builder()
                .blockedDates(List.of(
                        createAvailabilityResponse(100L, START_DATE),
                        createAvailabilityResponse(101L, START_DATE.plusDays(1))
                ))
                .affectedPendingRequestCount(3)
                .build();

        when(availabilityService.blockCarDates(eq(CAR_ID), eq(OWNER_ID), any(CarAvailabilityRequestDTO.class)))
                .thenReturn(response);

        mockMvc.perform(post("/cars/{carId}/availability/block", CAR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startDate": "2099-06-01",
                                  "endDate": "2099-06-03",
                                  "reason": "MAINTENANCE"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.blockedDates[0].id").value(100))
                .andExpect(jsonPath("$.blockedDates[0].carId").value(CAR_ID))
                .andExpect(jsonPath("$.blockedDates[0].unavailableDate").value("2099-06-01"))
                .andExpect(jsonPath("$.blockedDates[0].reason").value("MAINTENANCE"))
                .andExpect(jsonPath("$.blockedDates[1].id").value(101))
                .andExpect(jsonPath("$.blockedDates[1].unavailableDate").value("2099-06-02"))
                .andExpect(jsonPath("$.affectedPendingRequestCount").value(3));

        ArgumentCaptor<CarAvailabilityRequestDTO> requestCaptor = ArgumentCaptor.forClass(CarAvailabilityRequestDTO.class);

        verify(availabilityService).blockCarDates(eq(CAR_ID), eq(OWNER_ID), requestCaptor.capture());

        CarAvailabilityRequestDTO capturedRequest = requestCaptor.getValue();

        assertAll(
                () -> assertEquals(
                        START_DATE,
                        capturedRequest.getStartDate()
                ),
                () -> assertEquals(
                        END_DATE,
                        capturedRequest.getEndDate()
                ),
                () -> assertEquals(
                        UnavailabilityReason.MAINTENANCE,
                        capturedRequest.getReason()
                )
        );
    }

    @Test
    void shouldRejectBlockRequestWithMissingRequiredFields() throws Exception {
        mockMvc.perform(post("/cars/{carId}/availability/block", CAR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(330))
                .andExpect(jsonPath("$.businessErrorDescription").value("Validation failed"))
                .andExpect(jsonPath(
                        "$.validationErrors",
                        hasItem("startDate: Start date is required")
                ))
                .andExpect(jsonPath(
                        "$.validationErrors",
                        hasItem("endDate: End date is required")
                ))
                .andExpect(jsonPath(
                        "$.validationErrors",
                        hasItem("reason: Reason is required")
                ));

        verifyNoInteractions(availabilityService);
    }

    @Test
    void shouldRejectUnknownUnavailabilityReason() throws Exception {
        mockMvc.perform(post("/cars/{carId}/availability/block", CAR_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startDate": "2099-06-01",
                                  "endDate": "2099-06-03",
                                  "reason": "VACATION"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(309))
                .andExpect(jsonPath("$.businessErrorDescription").value(
                        "Invalid enum field value"
                ))
                .andExpect(jsonPath("$.error").value(
                        "Invalid value 'VACATION' for field 'reason'. Supported values are: "
                                + "RENTED, MAINTENANCE, PERSONAL_USE, OTHER."
                ));

        verifyNoInteractions(availabilityService);
    }

    @Test
    void shouldUnblockCarDatesFromQueryParameters() throws Exception {
        mockMvc.perform(delete("/cars/{carId}/availability/unblock", CAR_ID)
                        .param("startDate", "2099-06-01")
                        .param("endDate", "2099-06-03"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(availabilityService).unblockCarDates(
                CAR_ID,
                OWNER_ID,
                START_DATE,
                END_DATE
        );
    }

    @Test
    void shouldRejectUnblockRequestWithMalformedDate() throws Exception {
        mockMvc.perform(delete("/cars/{carId}/availability/unblock", CAR_ID)
                        .param("startDate", "not-a-date")
                        .param("endDate", "2099-06-03"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(328))
                .andExpect(jsonPath("$.businessErrorDescription").value(
                        "Invalid parameter type"
                ))
                .andExpect(jsonPath("$.error").value(
                        "Invalid value 'not-a-date' for parameter 'startDate' - expected type: LocalDate"
                ));

        verifyNoInteractions(availabilityService);
    }

    private CarAvailabilityResponseDTO createAvailabilityResponse(Long availabilityId, LocalDate unavailableDate) {
        return CarAvailabilityResponseDTO.builder()
                .id(availabilityId)
                .carId(CAR_ID)
                .unavailableDate(unavailableDate)
                .reason(UnavailabilityReason.MAINTENANCE)
                .createdAt(LocalDateTime.of(
                        2099,
                        5,
                        20,
                        10,
                        30
                ))
                .build();
    }
}
