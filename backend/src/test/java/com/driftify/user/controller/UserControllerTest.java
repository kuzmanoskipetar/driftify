package com.driftify.user.controller;

import com.driftify.auth.passwordchange.dto.PasswordChangeRequest;
import com.driftify.car.listing.dto.CarResponseDTO;
import com.driftify.auth.security.filter.JwtFilter;
import com.driftify.auth.passwordchange.exception.IncorrectCurrentPasswordException;
import com.driftify.auth.exception.NewPasswordDoesNotMatchException;
import com.driftify.user.dto.*;
import com.driftify.user.model.User;
import com.driftify.user.service.UserService;
import com.driftify.auth.passwordchange.service.PasswordChangeService;
import com.driftify.auth.refreshtoken.service.RefreshTokenCookieFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = UserController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = JwtFilter.class
        )
)
@AutoConfigureMockMvc(addFilters = false)
class UserControllerTest {

    private static final Long USER_ID = 2L;
    private static final Long CAR_ID = 10L;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private PasswordChangeService passwordChangeService;

    @MockitoBean
    private RefreshTokenCookieFactory refreshTokenCookieFactory;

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
    void shouldReturnAuthenticatedUserProfile() throws Exception {
        UserResponseDTO response = createUserResponse();

        when(userService.getMyProfile(USER_ID))
                .thenReturn(response);

        mockMvc.perform(get("/users/me"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(USER_ID))
                .andExpect(jsonPath("$.username").value("drift_user"))
                .andExpect(jsonPath("$.email").value("user@example.com"))
                .andExpect(jsonPath("$.phoneNumber").value("+38970123456"));

        verify(userService).getMyProfile(USER_ID);
    }

    @Test
    void shouldUpdateAuthenticatedUserProfile() throws Exception {
        UserResponseDTO response = createUserResponse();
        response.setFirstName("Driftify");
        response.setPhoneNumber("+38970987654");

        when(userService.updateMyProfile(eq(USER_ID), any(UserUpdateDTO.class)))
                .thenReturn(response);

        mockMvc.perform(patch("/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Driftify",
                                  "phoneNumber": "+38970987654"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(USER_ID))
                .andExpect(jsonPath("$.firstName").value("Driftify"))
                .andExpect(jsonPath("$.phoneNumber").value("+38970987654"));

        ArgumentCaptor<UserUpdateDTO> updateCaptor = ArgumentCaptor.forClass(UserUpdateDTO.class);

        verify(userService).updateMyProfile(eq(USER_ID), updateCaptor.capture());

        UserUpdateDTO capturedUpdate = updateCaptor.getValue();

        assertAll(
                () -> assertEquals(
                        "Driftify",
                        capturedUpdate.getFirstName()
                ),
                () -> assertEquals(
                        "+38970987654",
                        capturedUpdate.getPhoneNumber()
                )
        );
    }

    @Test
    void shouldRejectProfileUpdateWithTooShortFirstName() throws Exception {
        mockMvc.perform(patch("/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "D"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(330))
                .andExpect(jsonPath("$.businessErrorDescription").value("Validation failed"))
                .andExpect(jsonPath(
                        "$.validationErrors",
                        hasItem("firstName: First name must be between 2 and 50 characters")
                ));

        verifyNoInteractions(userService);
    }

    @ParameterizedTest
    @CsvSource({
            "firstName, 'firstName: First name cannot be blank'",
            "lastName, 'lastName: Last name cannot be blank'"
    })
    void shouldRejectProfileUpdateWithWhitespaceOnlyIdentityField(String fieldName, String expectedMessage) throws Exception {
        mockMvc.perform(patch("/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "%s": "       "
                            }
                            """.formatted(fieldName)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(330))
                .andExpect(jsonPath("$.businessErrorDescription").value("Validation failed"))
                .andExpect(jsonPath(
                        "$.validationErrors",
                        hasItem(expectedMessage)
                ));

        verifyNoInteractions(userService);
    }

    @Test
    void shouldAllowBlankPhoneNumberForRemoval() throws Exception {
        UserResponseDTO response = createUserResponse();
        response.setPhoneNumber(null);

        when(userService.updateMyProfile(eq(USER_ID), any(UserUpdateDTO.class)))
                .thenReturn(response);

        mockMvc.perform(patch("/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "phoneNumber": "   "
                                }
                                """))
                .andExpect(status().isOk());

        ArgumentCaptor<UserUpdateDTO> updateCaptor = ArgumentCaptor.forClass(UserUpdateDTO.class);

        verify(userService).updateMyProfile(eq(USER_ID), updateCaptor.capture());

        assertEquals("   ", updateCaptor.getValue().getPhoneNumber());
    }

    @Test
    void shouldReturnPublicProfileWithoutPrivateContactInformation() throws Exception {
        UserPublicResponseDTO response = createPublicUserResponse();

        when(userService.getPublicProfile(USER_ID))
                .thenReturn(response);

        mockMvc.perform(get("/users/{userId}", USER_ID))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(USER_ID))
                .andExpect(jsonPath("$.username").value("drift_user"))
                .andExpect(jsonPath("$.reputation.asOwner.averageRating").value(4.8))
                .andExpect(jsonPath("$.reputation.asOwner.reviewCount").value(10))
                .andExpect(jsonPath("$.reputation.asRenter.averageRating").value(4.9))
                .andExpect(jsonPath("$.reputation.asRenter.reviewCount").value(6))
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.phoneNumber").doesNotExist());

        verify(userService).getPublicProfile(USER_ID);
    }

    @Test
    void shouldReturnAuthenticatedUserDashboard() throws Exception {
        DashboardResponseDTO response = DashboardResponseDTO.builder()
                .profile(createUserResponse())
                .asOwner(
                        DashboardResponseDTO.OwnerStats.builder()
                                .totalListings(3)
                                .pendingRequests(2)
                                .upcomingRentals(1)
                                .ongoingRentals(1)
                                .awaitingCompletion(0)
                                .completedRentals(12)
                                .totalRevenue(new BigDecimal("4200.00"))
                                .averageRating(4.8)
                                .reviewCount(9)
                                .build()
                )
                .asRenter(
                        DashboardResponseDTO.RenterStats.builder()
                                .totalRentalRequests(10)
                                .pendingRequests(1)
                                .upcomingRentals(2)
                                .ongoingRentals(0)
                                .awaitingCompletion(1)
                                .completedRentals(7)
                                .totalSpent(new BigDecimal("1600.00"))
                                .averageRating(4.9)
                                .reviewCount(6)
                                .build()
                )
                .build();

        when(userService.getDashboard(USER_ID))
                .thenReturn(response);

        mockMvc.perform(get("/users/me/dashboard"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.profile.id").value(USER_ID))
                .andExpect(jsonPath("$.asOwner.totalListings").value(3))
                .andExpect(jsonPath("$.asOwner.totalRevenue").value(4200.00))
                .andExpect(jsonPath("$.asRenter.totalRentalRequests").value(10))
                .andExpect(jsonPath("$.asRenter.totalSpent").value(1600.00));

        verify(userService).getDashboard(USER_ID);
    }

    @Test
    void shouldUseDefaultPaginationForAuthenticatedUserCars() throws Exception {
        CarResponseDTO carResponse = CarResponseDTO.builder()
                .id(CAR_ID)
                .ownerId(USER_ID)
                .brand("BMW")
                .model("M3")
                .build();

        Page<CarResponseDTO> page = new PageImpl<>(List.of(carResponse));

        when(userService.getMyCars(eq(USER_ID), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/users/me/cars"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.content[0].id").value(CAR_ID))
                .andExpect(jsonPath("$.content[0].ownerId").value(USER_ID));

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);

        verify(userService).getMyCars(eq(USER_ID), pageableCaptor.capture());

        Pageable capturedPageable = pageableCaptor.getValue();
        Sort.Order createdAtOrder = capturedPageable.getSort().getOrderFor("createdAt");

        assertAll(
                () -> assertEquals(0, capturedPageable.getPageNumber()),
                () -> assertEquals(10, capturedPageable.getPageSize())
        );

        assertNotNull(createdAtOrder);
        assertEquals("createdAt", createdAtOrder.getProperty());

        assertEquals(Sort.Direction.DESC, createdAtOrder.getDirection());
    }

    @Test
    void shouldRejectPageSizeAboveMaximum() throws Exception {
        mockMvc.perform(get("/users/me/cars")
                        .param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.businessErrorCode").value(330))
                .andExpect(jsonPath("$.businessErrorDescription").value("Validation failed"))
                .andExpect(jsonPath(
                        "$.validationErrors",
                        hasItem("size: Page size must not exceed 100")
                ));

        verifyNoInteractions(userService);
    }

    @Test
    void shouldChangePasswordAndClearRefreshTokenCookie() throws Exception {
        ResponseCookie clearedCookie = ResponseCookie
                .from("driftify_refresh_token", "")
                .path("/api/v1/auth")
                .maxAge(0)
                .httpOnly(true)
                .build();

        when(refreshTokenCookieFactory.clear())
                .thenReturn(clearedCookie);

        mockMvc.perform(patch("/users/me/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword": "current-password",
                                  "newPassword": "NewPassword1!",
                                  "confirmNewPassword": "NewPassword1!"
                                }
                                """))
                .andExpect(status().isNoContent())
                .andExpect(cookie().value("driftify_refresh_token", ""))
                .andExpect(cookie().path("driftify_refresh_token", "/api/v1/auth"))
                .andExpect(cookie().httpOnly("driftify_refresh_token", true))
                .andExpect(cookie().maxAge("driftify_refresh_token", 0));

        ArgumentCaptor<PasswordChangeRequest> requestCaptor =
                ArgumentCaptor.forClass(PasswordChangeRequest.class);

        verify(passwordChangeService).changePassword(eq(USER_ID), requestCaptor.capture());
        verify(refreshTokenCookieFactory).clear();

        PasswordChangeRequest capturedRequest = requestCaptor.getValue();

        assertAll(
                () -> assertEquals("current-password", capturedRequest.getCurrentPassword()),
                () -> assertEquals("NewPassword1!", capturedRequest.getNewPassword()),
                () -> assertEquals("NewPassword1!", capturedRequest.getConfirmNewPassword())
        );
    }

    @Test
    void shouldRejectPasswordChangeWithInvalidRequest() throws Exception {
        mockMvc.perform(patch("/users/me/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword": "",
                                  "newPassword": "short",
                                  "confirmNewPassword": ""
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.businessErrorCode").value(330))
                .andExpect(jsonPath(
                        "$.validationErrors",
                        hasItem("currentPassword: Current password is required")
                ))
                .andExpect(jsonPath(
                        "$.validationErrors",
                        hasItem("newPassword: New password must be between 8 and 128 characters long and include uppercase, lowercase, number, and special characters")
                ))
                .andExpect(jsonPath(
                        "$.validationErrors",
                        hasItem("confirmNewPassword: New password confirmation is required")
                ));

        verifyNoInteractions(passwordChangeService, refreshTokenCookieFactory);
    }

    @Test
    void shouldReturnBadRequestWhenCurrentPasswordIsIncorrect() throws Exception {
        doThrow(new IncorrectCurrentPasswordException("The current password provided is incorrect"))
                .when(passwordChangeService)
                .changePassword(eq(USER_ID), any(PasswordChangeRequest.class));

        mockMvc.perform(patch("/users/me/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword": "wrong-password",
                                  "newPassword": "NewPassword1!",
                                  "confirmNewPassword": "NewPassword1!"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.businessErrorCode").value(300))
                .andExpect(jsonPath("$.businessErrorDescription").value(
                        "The current password provided is incorrect"
                ))
                .andExpect(jsonPath("$.error").value(
                        "The current password provided is incorrect"
                ));

        verify(passwordChangeService).changePassword(eq(USER_ID), any(PasswordChangeRequest.class));
        verifyNoInteractions(refreshTokenCookieFactory);
    }

    @Test
    void shouldReturnBadRequestWhenNewPasswordsDoNotMatch() throws Exception {
        doThrow(new NewPasswordDoesNotMatchException("The new password and confirmation do not match"))
                .when(passwordChangeService)
                .changePassword(eq(USER_ID), any(PasswordChangeRequest.class));

        mockMvc.perform(patch("/users/me/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "currentPassword": "current-password",
                                  "newPassword": "NewPassword1!",
                                  "confirmNewPassword": "different-password"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.businessErrorCode").value(301))
                .andExpect(jsonPath("$.businessErrorDescription").value(
                        "The new password does not match"
                ))
                .andExpect(jsonPath("$.error").value(
                        "The new password and confirmation do not match"
                ));

        verify(passwordChangeService).changePassword(eq(USER_ID), any(PasswordChangeRequest.class));
        verifyNoInteractions(refreshTokenCookieFactory);
    }

    private UserResponseDTO createUserResponse() {
        return UserResponseDTO.builder()
                .id(USER_ID)
                .username("drift_user")
                .firstName("Driftify")
                .lastName("User")
                .email("user@example.com")
                .phoneNumber("+38970123456")
                .profilePictureURL("https://example.com/profile.jpg")
                .emailVerified(true)
                .createdAt(LocalDateTime.of(
                        2026,
                        1,
                        10,
                        12,
                        30
                ))
                .build();
    }

    private UserPublicResponseDTO createPublicUserResponse() {
        RoleReputationDTO ownerReputation =
                RoleReputationDTO.builder()
                        .averageRating(4.8)
                        .reviewCount(10)
                        .completedRentals(12)
                        .build();

        RoleReputationDTO renterReputation =
                RoleReputationDTO.builder()
                        .averageRating(4.9)
                        .reviewCount(6)
                        .completedRentals(7)
                        .build();

        UserReputationDTO reputation =
                UserReputationDTO.builder()
                        .asOwner(ownerReputation)
                        .asRenter(renterReputation)
                        .build();

        return UserPublicResponseDTO.builder()
                .id(USER_ID)
                .username("drift_user")
                .firstName("Driftify")
                .lastName("User")
                .profilePictureURL("https://example.com/profile.jpg")
                .reputation(reputation)
                .memberSince(LocalDateTime.of(
                        2026,
                        1,
                        10,
                        12,
                        30
                ))
                .build();
    }
}
