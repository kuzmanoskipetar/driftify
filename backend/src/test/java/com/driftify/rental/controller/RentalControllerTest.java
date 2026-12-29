package com.driftify.rental.controller;

import com.driftify.config.BeansConfig;
import com.driftify.auth.security.filter.JwtFilter;
import com.driftify.user.model.User;
import com.driftify.rental.dto.RentalRequestDTO;
import com.driftify.rental.dto.RentalResponseDTO;
import com.driftify.rental.dto.RentalStatusResponseDTO;
import com.driftify.rental.dto.RentalStatusUpdateDTO;
import com.driftify.rental.model.enumeration.RentalCancellationReason;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.rental.service.RentalService;
import com.driftify.auth.service.impl.UserDetailsServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.hasItems;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = RentalController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = JwtFilter.class
        )
)
@AutoConfigureMockMvc(addFilters = false)
@Import(BeansConfig.class)
class RentalControllerTest {

    private static final Long USER_ID = 2L;
    private static final Long CAR_ID = 10L;
    private static final Long RENTAL_ID = 100L;

    private static final LocalDate START_DATE =
            LocalDate.of(2027, 1, 10);

    private static final LocalDate END_DATE =
            LocalDate.of(2027, 1, 13);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RentalService rentalService;

    @MockitoBean
    private UserDetailsServiceImpl userDetailsService;

    @BeforeEach
    void setUpAuthentication() {
        User authenticatedUser = User.builder()
                .id(USER_ID)
                .username("drift_user")
                .roles(List.of())
                .build();

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        authenticatedUser,
                        null,
                        authenticatedUser.getAuthorities()
                );

        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldCreateRentalFromValidRequest() throws Exception {
        RentalResponseDTO response = createRentalResponse();

        when(rentalService.createRental(eq(USER_ID), any(RentalRequestDTO.class)))
                .thenReturn(response);

        mockMvc.perform(post("/rentals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "startDate": "2027-01-10",
                                  "endDate": "2027-01-13",
                                  "carId": 10
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string(
                        HttpHeaders.LOCATION,
                        "http://localhost/rentals/" + RENTAL_ID
                ))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(RENTAL_ID))
                .andExpect(jsonPath("$.carId").value(CAR_ID))
                .andExpect(jsonPath("$.renterId").value(USER_ID))
                .andExpect(jsonPath("$.startDate").value("2027-01-10"))
                .andExpect(jsonPath("$.endDate").value("2027-01-13"))
                .andExpect(jsonPath("$.scheduledPickupAt").value("2027-01-10T14:00:00"))
                .andExpect(jsonPath("$.scheduledReturnAt").value("2027-01-13T10:00:00"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.paymentStatus").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.totalDays").value(3))
                .andExpect(jsonPath("$.totalPrice").value(300.00));

        ArgumentCaptor<RentalRequestDTO> requestCaptor = ArgumentCaptor.forClass(RentalRequestDTO.class);

        verify(rentalService).createRental(eq(USER_ID), requestCaptor.capture());

        RentalRequestDTO capturedRequest = requestCaptor.getValue();

        assertAll(
                () -> assertEquals(START_DATE, capturedRequest.getStartDate()),
                () -> assertEquals(END_DATE, capturedRequest.getEndDate()),
                () -> assertEquals(CAR_ID, capturedRequest.getCarId())
        );
    }

    @Test
    void shouldRejectRentalRequestWithMissingRequiredFields() throws Exception {
        mockMvc.perform(post("/rentals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(330))
                .andExpect(jsonPath("$.businessErrorDescription").value("Validation failed"))
                .andExpect(jsonPath("$.validationErrors", hasItems(
                        "startDate: Start date is required",
                        "endDate: End date is required",
                        "carId: Car ID is required"
                )));

        verifyNoInteractions(rentalService);
    }

    @Test
    void shouldReturnAuthenticatedUserRentals() throws Exception {
        RentalResponseDTO response = createRentalResponse();

        PageImpl<RentalResponseDTO> rentalPage = new PageImpl<>(
                List.of(response),
                PageRequest.of(1, 5),
                6
        );

        when(rentalService.getUserRentals(USER_ID, 1, 5))
                .thenReturn(rentalPage);

        mockMvc.perform(get("/rentals/user")
                        .param("page", "1")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.content[0].id").value(RENTAL_ID))
                .andExpect(jsonPath("$.content[0].renterId").value(USER_ID))
                .andExpect(jsonPath("$.content[0].status").value("PENDING"))
                .andExpect(jsonPath("$.page.number").value(1))
                .andExpect(jsonPath("$.page.size").value(5))
                .andExpect(jsonPath("$.page.totalElements").value(6))
                .andExpect(jsonPath("$.page.totalPages").value(2));

        verify(rentalService).getUserRentals(USER_ID, 1, 5);
    }

    @Test
    void shouldReturnAuthenticatedOwnerRentals() throws Exception {
        RentalResponseDTO response = createRentalResponse();

        PageImpl<RentalResponseDTO> rentalPage = new PageImpl<>(
                List.of(response),
                PageRequest.of(0, 10),
                1
        );

        when(rentalService.getOwnerRentals(USER_ID, 0, 10))
                .thenReturn(rentalPage);

        mockMvc.perform(get("/rentals/owner"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.content[0].id").value(RENTAL_ID))
                .andExpect(jsonPath("$.content[0].carId").value(CAR_ID))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(10))
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.page.totalPages").value(1));

        verify(rentalService).getOwnerRentals(USER_ID, 0, 10);
    }

    @Test
    void shouldReturnRentalByIdForAuthenticatedUser() throws Exception {
        RentalResponseDTO response = createRentalResponse();

        when(rentalService.getRentalById(USER_ID, RENTAL_ID))
                .thenReturn(response);

        mockMvc.perform(get("/rentals/{rentalId}", RENTAL_ID))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(RENTAL_ID))
                .andExpect(jsonPath("$.carId").value(CAR_ID))
                .andExpect(jsonPath("$.renterId").value(USER_ID))
                .andExpect(jsonPath("$.paymentStatus").doesNotHaveJsonPath());

        verify(rentalService).getRentalById(USER_ID, RENTAL_ID);
    }

    @Test
    void shouldUpdateRentalStatusFromValidRequest() throws Exception {
        LocalDateTime updatedAt = LocalDateTime.of(2027, 1, 5, 12, 30);

        RentalStatusResponseDTO response = RentalStatusResponseDTO.builder()
                .oldStatus(RentalStatus.PENDING)
                .newStatus(RentalStatus.APPROVED)
                .updatedAt(updatedAt)
                .build();

        when(rentalService.updateRentalStatus(eq(RENTAL_ID), eq(USER_ID), any(RentalStatusUpdateDTO.class)))
                .thenReturn(response);

        mockMvc.perform(patch("/rentals/{rentalId}/status", RENTAL_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "APPROVED"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.oldStatus").value("PENDING"))
                .andExpect(jsonPath("$.newStatus").value("APPROVED"))
                .andExpect(jsonPath("$.updatedAt").value("2027-01-05T12:30:00"));

        ArgumentCaptor<RentalStatusUpdateDTO> updateCaptor = ArgumentCaptor.forClass(RentalStatusUpdateDTO.class);

        verify(rentalService).updateRentalStatus(eq(RENTAL_ID), eq(USER_ID), updateCaptor.capture());

        assertEquals(RentalStatus.APPROVED, updateCaptor.getValue().getStatus());
    }

    @Test
    void shouldRejectUnknownRentalStatus() throws Exception {
        mockMvc.perform(patch("/rentals/{rentalId}/status", RENTAL_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "ACCEPTED"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(309))
                .andExpect(jsonPath("$.businessErrorDescription").value("Invalid enum field value"))
                .andExpect(jsonPath("$.error").value(
                        "Invalid value 'ACCEPTED' for field 'status'. Supported values are: "
                                + "PENDING, APPROVED, REJECTED, UNAVAILABLE, EXPIRED, PICKED_UP, RETURNED, "
                                + "COMPLETED, CANCELLED, NO_SHOW, OWNER_NO_SHOW."
                ));

        verifyNoInteractions(rentalService);
    }

    @Test
    void shouldAcceptCaseInsensitiveCancellationReason() throws Exception {
        LocalDateTime updatedAt = LocalDateTime.of(2027, 1, 5, 12, 30);

        RentalStatusResponseDTO response = RentalStatusResponseDTO.builder()
                .oldStatus(RentalStatus.PENDING)
                .newStatus(RentalStatus.CANCELLED)
                .updatedAt(updatedAt)
                .build();

        when(rentalService.updateRentalStatus(eq(RENTAL_ID), eq(USER_ID), any(RentalStatusUpdateDTO.class)))
                .thenReturn(response);

        mockMvc.perform(patch("/rentals/{rentalId}/status", RENTAL_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "cancelled",
                                  "cancellationReason": "change_of_plans"
                                }
                                """))
                .andExpect(status().isOk());

        ArgumentCaptor<RentalStatusUpdateDTO> updateCaptor = ArgumentCaptor.forClass(RentalStatusUpdateDTO.class);

        verify(rentalService).updateRentalStatus(eq(RENTAL_ID), eq(USER_ID), updateCaptor.capture());

        RentalStatusUpdateDTO capturedUpdate = updateCaptor.getValue();

        assertAll(
                () -> assertEquals(RentalStatus.CANCELLED, capturedUpdate.getStatus()),
                () -> assertEquals(
                        RentalCancellationReason.CHANGE_OF_PLANS,
                        capturedUpdate.getCancellationReason()
                )
        );
    }

    @Test
    void shouldRejectUnknownCancellationReason() throws Exception {
        mockMvc.perform(patch("/rentals/{rentalId}/status", RENTAL_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "CANCELLED",
                                  "cancellationReason": "BAD_WEATHER"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(309))
                .andExpect(jsonPath("$.businessErrorDescription").value("Invalid enum field value"))
                .andExpect(jsonPath("$.error").value(
                        "Invalid value 'BAD_WEATHER' for field 'cancellationReason'. Supported values are: "
                                + "CHANGE_OF_PLANS, VEHICLE_UNAVAILABLE, SAFETY_CONCERN, RENTER_NO_SHOW, "
                                + "OWNER_NO_SHOW, OTHER."
                ));

        verifyNoInteractions(rentalService);
    }

    @Test
    void shouldRejectMalformedRequestBodyWithoutReportingEnumError() throws Exception {
        mockMvc.perform(patch("/rentals/{rentalId}/status", RENTAL_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "CANCELLED"
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(338))
                .andExpect(jsonPath("$.businessErrorDescription").value("Invalid request body"))
                .andExpect(jsonPath("$.error").value(
                        "The request body contains malformed or unreadable JSON."
                ));

        verifyNoInteractions(rentalService);
    }

    private RentalResponseDTO createRentalResponse() {
        return RentalResponseDTO.builder()
                .id(RENTAL_ID)
                .carId(CAR_ID)
                .renterId(USER_ID)
                .startDate(START_DATE)
                .endDate(END_DATE)
                .scheduledPickupAt(START_DATE.atTime(14, 0))
                .scheduledReturnAt(END_DATE.atTime(10, 0))
                .status(RentalStatus.PENDING)
                .dailyRate(new BigDecimal("100.00"))
                .totalDays(3L)
                .totalPrice(new BigDecimal("300.00"))
                .createdAt(LocalDateTime.of(2027, 1, 5, 10, 30))
                .build();
    }
}
