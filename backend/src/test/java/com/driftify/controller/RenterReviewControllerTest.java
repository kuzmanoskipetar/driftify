package com.driftify.controller;

import com.driftify.config.filter.JwtFilter;
import com.driftify.model.User;
import com.driftify.model.dto.RenterReviewRequestDTO;
import com.driftify.model.dto.RenterReviewResponseDTO;
import com.driftify.service.RenterReviewService;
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
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
        controllers = RenterReviewController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = JwtFilter.class
        )
)
@AutoConfigureMockMvc(addFilters = false)
class RenterReviewControllerTest {

    private static final Long OWNER_ID = 1L;
    private static final Long RENTER_ID = 2L;
    private static final Long RENTAL_ID = 100L;
    private static final Long REVIEW_ID = 200L;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RenterReviewService renterReviewService;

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
    void shouldCreateRenterReviewFromValidRequest() throws Exception {
        RenterReviewResponseDTO response = createReviewResponse();

        when(renterReviewService.createReview(eq(OWNER_ID), any(RenterReviewRequestDTO.class)))
                .thenReturn(response);

        mockMvc.perform(post("/renter-reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "rentalId": 100,
                                  "rating": 5,
                                  "comment": "Responsible and reliable renter."
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(REVIEW_ID))
                .andExpect(jsonPath("$.rentalId").value(RENTAL_ID))
                .andExpect(jsonPath("$.renterId").value(RENTER_ID))
                .andExpect(jsonPath("$.reviewerId").value(OWNER_ID))
                .andExpect(jsonPath("$.rating").value(5))
                .andExpect(jsonPath("$.comment").value("Responsible and reliable renter."));

        ArgumentCaptor<RenterReviewRequestDTO> requestCaptor = ArgumentCaptor.forClass(RenterReviewRequestDTO.class);

        verify(renterReviewService).createReview(eq(OWNER_ID), requestCaptor.capture());

        RenterReviewRequestDTO capturedRequest = requestCaptor.getValue();

        assertAll(
                () -> assertEquals(RENTAL_ID, capturedRequest.getRentalId()),
                () -> assertEquals(5, capturedRequest.getRating()),
                () -> assertEquals("Responsible and reliable renter.", capturedRequest.getComment())
        );
    }

    @Test
    void shouldRejectRenterReviewWithRatingBelowMinimum() throws Exception {
        mockMvc.perform(post("/renter-reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "rentalId": 100,
                                  "rating": 0,
                                  "comment": "Invalid rating"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(330))
                .andExpect(jsonPath("$.businessErrorDescription").value("Validation failed"))
                .andExpect(jsonPath(
                        "$.validationErrors",
                        hasItem("Rating must be between 1 and 5")
                ));

        verifyNoInteractions(renterReviewService);
    }

    @Test
    void shouldReturnPaginatedReviewsForRenter() throws Exception {
        RenterReviewResponseDTO response = createReviewResponse();

        Page<RenterReviewResponseDTO> resultPage = new PageImpl<>(
                List.of(response),
                PageRequest.of(2, 5),
                11
        );

        when(renterReviewService.getReviewsByRenter(RENTER_ID, 2, 5))
                .thenReturn(resultPage);

        mockMvc.perform(get("/renter-reviews/renter/{renterId}", RENTER_ID)
                        .param("page", "2")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.content[0].id").value(REVIEW_ID))
                .andExpect(jsonPath("$.content[0].renterId").value(RENTER_ID))
                .andExpect(jsonPath("$.content[0].rating").value(5))
                .andExpect(jsonPath("$.page.number").value(2))
                .andExpect(jsonPath("$.page.size").value(5))
                .andExpect(jsonPath("$.page.totalElements").value(11))
                .andExpect(jsonPath("$.page.totalPages").value(3));

        verify(renterReviewService).getReviewsByRenter(RENTER_ID, 2, 5);
    }

    @Test
    void shouldRejectRenterReviewPageSizeAboveMaximum() throws Exception {
        mockMvc.perform(get("/renter-reviews/renter/{renterId}", RENTER_ID)
                        .param("page", "0")
                        .param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(330))
                .andExpect(jsonPath("$.businessErrorDescription").value("Validation failed"))
                .andExpect(jsonPath(
                        "$.validationErrors",
                        hasItem("size: Page size must not exceed 100")
                ));

        verifyNoInteractions(renterReviewService);
    }

    @Test
    void shouldReturnPaginatedReviewsWrittenByAuthenticatedOwner() throws Exception {
        RenterReviewResponseDTO response = createReviewResponse();

        Page<RenterReviewResponseDTO> resultPage = new PageImpl<>(
                List.of(response),
                PageRequest.of(0, 10),
                1
        );

        when(renterReviewService.getReviewsWrittenByOwner(OWNER_ID, 0, 10))
                .thenReturn(resultPage);

        mockMvc.perform(get("/renter-reviews/my-reviews"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.content[0].id").value(REVIEW_ID))
                .andExpect(jsonPath("$.content[0].reviewerId").value(OWNER_ID))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(10))
                .andExpect(jsonPath("$.page.totalElements").value(1));

        verify(renterReviewService).getReviewsWrittenByOwner(OWNER_ID, 0, 10);
    }

    @Test
    void shouldReturnAuthenticatedOwnerReviewForRental() throws Exception {
        RenterReviewResponseDTO response = createReviewResponse();

        when(renterReviewService.getOwnerReviewForRental(RENTAL_ID, OWNER_ID))
                .thenReturn(response);

        mockMvc.perform(get("/renter-reviews/my-reviews/{rentalId}", RENTAL_ID))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(REVIEW_ID))
                .andExpect(jsonPath("$.rentalId").value(RENTAL_ID))
                .andExpect(jsonPath("$.reviewerId").value(OWNER_ID));

        verify(renterReviewService).getOwnerReviewForRental(RENTAL_ID, OWNER_ID);
    }

    private RenterReviewResponseDTO createReviewResponse() {
        return RenterReviewResponseDTO.builder()
                .id(REVIEW_ID)
                .rentalId(RENTAL_ID)
                .renterId(RENTER_ID)
                .reviewerId(OWNER_ID)
                .reviewerName("Drift Owner")
                .rating(5)
                .comment("Responsible and reliable renter.")
                .createdAt(LocalDateTime.of(
                        2026,
                        6,
                        20,
                        12,
                        30
                ))
                .build();
    }
}
