package com.driftify.review.controller;

import com.driftify.auth.security.filter.JwtFilter;
import com.driftify.user.model.User;
import com.driftify.review.dto.CarReviewRequestDTO;
import com.driftify.review.dto.CarReviewResponseDTO;
import com.driftify.review.service.CarReviewService;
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
import org.springframework.http.HttpHeaders;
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
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = CarReviewController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = JwtFilter.class
        )
)
@AutoConfigureMockMvc(addFilters = false)
class CarReviewControllerTest {

    private static final Long REVIEWER_ID = 2L;
    private static final Long CAR_ID = 10L;
    private static final Long RENTAL_ID = 100L;
    private static final Long REVIEW_ID = 200L;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CarReviewService carReviewService;

    @BeforeEach
    void setUpAuthentication() {
        User authenticatedReviewer = User.builder()
                .id(REVIEWER_ID)
                .username("drift_reviewer")
                .roles(List.of())
                .build();

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        authenticatedReviewer,
                        null,
                        authenticatedReviewer.getAuthorities()
                );

        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldCreateCarReviewFromValidRequest() throws Exception {
        CarReviewResponseDTO response = createReviewResponse();

        when(carReviewService.createReview(eq(REVIEWER_ID), any(CarReviewRequestDTO.class)))
                .thenReturn(response);

        mockMvc.perform(post("/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "rentalId": 100,
                                  "rating": 5,
                                  "comment": "Excellent car and rental experience."
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string(
                        HttpHeaders.LOCATION,
                        "http://localhost/reviews/my-reviews/" + RENTAL_ID
                ))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(REVIEW_ID))
                .andExpect(jsonPath("$.rentalId").value(RENTAL_ID))
                .andExpect(jsonPath("$.carId").value(CAR_ID))
                .andExpect(jsonPath("$.reviewerId").value(REVIEWER_ID))
                .andExpect(jsonPath("$.rating").value(5))
                .andExpect(jsonPath("$.comment").value("Excellent car and rental experience."));

        ArgumentCaptor<CarReviewRequestDTO> requestCaptor = ArgumentCaptor.forClass(CarReviewRequestDTO.class);

        verify(carReviewService).createReview(eq(REVIEWER_ID), requestCaptor.capture());

        CarReviewRequestDTO capturedRequest = requestCaptor.getValue();

        assertAll(
                () -> assertEquals(RENTAL_ID, capturedRequest.getRentalId()),
                () -> assertEquals(5, capturedRequest.getRating()),
                () -> assertEquals("Excellent car and rental experience.", capturedRequest.getComment())
        );
    }

    @Test
    void shouldRejectCarReviewWithRatingAboveMaximum() throws Exception {
        mockMvc.perform(post("/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "rentalId": 100,
                                  "rating": 6,
                                  "comment": "Invalid rating"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(330))
                .andExpect(jsonPath("$.businessErrorDescription").value("Validation failed"))
                .andExpect(jsonPath(
                        "$.validationErrors",
                        hasItem("rating: Rating must be between 1 and 5")
                ));

        verifyNoInteractions(carReviewService);
    }

    @Test
    void shouldReturnPaginatedReviewsForCar() throws Exception {
        CarReviewResponseDTO response = createReviewResponse();

        Page<CarReviewResponseDTO> resultPage = new PageImpl<>(
                List.of(response),
                PageRequest.of(2, 5),
                11
        );

        when(carReviewService.getReviewsByCar(CAR_ID, 2, 5))
                .thenReturn(resultPage);

        mockMvc.perform(get("/reviews/car/{carId}", CAR_ID)
                        .param("page", "2")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.content[0].id").value(REVIEW_ID))
                .andExpect(jsonPath("$.content[0].carId").value(CAR_ID))
                .andExpect(jsonPath("$.content[0].rating").value(5))
                .andExpect(jsonPath("$.page.number").value(2))
                .andExpect(jsonPath("$.page.size").value(5))
                .andExpect(jsonPath("$.page.totalElements").value(11))
                .andExpect(jsonPath("$.page.totalPages").value(3));

        verify(carReviewService).getReviewsByCar(CAR_ID, 2, 5);
    }

    @Test
    void shouldRejectNegativeReviewPageNumber() throws Exception {
        mockMvc.perform(get("/reviews/car/{carId}", CAR_ID)
                        .param("page", "-1")
                        .param("size", "10"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(330))
                .andExpect(jsonPath("$.businessErrorDescription").value("Validation failed"))
                .andExpect(jsonPath(
                        "$.validationErrors",
                        hasItem("page: Page must be zero or greater")
                ));

        verifyNoInteractions(carReviewService);
    }

    @Test
    void shouldReturnPaginatedReviewsWrittenByAuthenticatedUser() throws Exception {
        CarReviewResponseDTO response = createReviewResponse();

        Page<CarReviewResponseDTO> resultPage = new PageImpl<>(
                List.of(response),
                PageRequest.of(0, 10),
                1
        );

        when(carReviewService.getReviewsByReviewer(REVIEWER_ID, 0, 10))
                .thenReturn(resultPage);

        mockMvc.perform(get("/reviews/my-reviews"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.content[0].id").value(REVIEW_ID))
                .andExpect(jsonPath("$.content[0].reviewerId").value(REVIEWER_ID))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(10))
                .andExpect(jsonPath("$.page.totalElements").value(1));

        verify(carReviewService).getReviewsByReviewer(REVIEWER_ID, 0, 10);
    }

    @Test
    void shouldReturnAuthenticatedUserReviewForRental() throws Exception {
        CarReviewResponseDTO response = createReviewResponse();

        when(carReviewService.getReviewByRentalAndUser(RENTAL_ID, REVIEWER_ID))
                .thenReturn(response);

        mockMvc.perform(get(
                        "/reviews/my-reviews/{rentalId}", RENTAL_ID))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(REVIEW_ID))
                .andExpect(jsonPath("$.rentalId").value(RENTAL_ID))
                .andExpect(jsonPath("$.reviewerId").value(REVIEWER_ID));

        verify(carReviewService).getReviewByRentalAndUser(RENTAL_ID, REVIEWER_ID);
    }

    private CarReviewResponseDTO createReviewResponse() {
        return CarReviewResponseDTO.builder()
                .id(REVIEW_ID)
                .rentalId(RENTAL_ID)
                .carId(CAR_ID)
                .reviewerId(REVIEWER_ID)
                .reviewerName("Drift Reviewer")
                .rating(5)
                .comment("Excellent car and rental experience.")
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
