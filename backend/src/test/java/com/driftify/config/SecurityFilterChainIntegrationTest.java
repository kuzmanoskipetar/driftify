package com.driftify.config;

import com.driftify.config.filter.JwtFilter;
import com.driftify.service.JwtService;
import io.jsonwebtoken.MalformedJwtException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.test.web.servlet.MockMvc;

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

@WebMvcTest(controllers = SecurityFilterChainIntegrationTest.SecurityTestController.class)
@Import({
        SecurityConfig.class,
        JwtFilter.class,
        JwtAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        SecurityFilterChainIntegrationTest.SecurityTestController.class,
})
class SecurityFilterChainIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private AuthenticationProvider authenticationProvider;

    @Test
    void shouldAllowPublicCarGetRequestWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/cars/42"))
                .andExpect(status().isOk())
                .andExpect(content().string("public"));

        verifyNoInteractions(jwtService, userDetailsService);
    }

    @Test
    void shouldAllowStripeWebhookWithoutAuthentication() throws Exception {
        mockMvc.perform(post("/payments/webhooks/stripe"))
                .andExpect(status().isOk())
                .andExpect(content().string("webhook"));

        verifyNoInteractions(jwtService, userDetailsService);
    }

    @Test
    void shouldProtectUnlistedNestedCarGetRequest() throws Exception {
        mockMvc.perform(get("/cars/42/private-owner-statistics"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.businessErrorCode").value(333))
                .andExpect(jsonPath("$.businessErrorDescription").value("Authentication is required"))
                .andExpect(jsonPath("$.error").value("Authentication is required"));

        verifyNoInteractions(jwtService, userDetailsService);
    }

    @Test
    void shouldRejectProtectedRequestWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/test/protected"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.businessErrorCode").value(333))
                .andExpect(jsonPath("$.businessErrorDescription").value("Authentication is required"))
                .andExpect(jsonPath("$.error").value("Authentication is required"));

        verifyNoInteractions(jwtService, userDetailsService);
    }

    @Test
    void shouldRejectProtectedRequestWithMalformedToken() throws Exception {
        when(jwtService.extractUsername("malformed-token"))
                .thenThrow(new MalformedJwtException("Malformed token"));

        mockMvc.perform(get("/test/protected")
                        .header("Authorization", "Bearer malformed-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.businessErrorCode").value(334))
                .andExpect(jsonPath("$.businessErrorDescription").value("Invalid or expired access token"))
                .andExpect(jsonPath("$.error").value("Invalid or expired access token"));

        verify(jwtService).extractUsername("malformed-token");
        verifyNoInteractions(userDetailsService);
    }

    @Test
    void shouldAuthenticateProtectedRequestWithValidToken() throws Exception {
        UserDetails userDetails = createUserDetails();

        when(jwtService.extractUsername("valid-token"))
                .thenReturn("drift_user");

        when(userDetailsService.loadUserByUsername("drift_user"))
                .thenReturn(userDetails);

        when(jwtService.validateToken(eq("valid-token"), any(UserDetails.class)))
                .thenReturn(true);

        mockMvc.perform(get("/test/protected")
                        .header("Authorization", "Bearer valid-token"))
                .andExpect(status().isOk())
                .andExpect(content().string("protected"));

        verify(jwtService).extractUsername("valid-token");
        verify(userDetailsService).loadUserByUsername("drift_user");
        verify(jwtService).validateToken("valid-token", userDetails);
    }

    @Test
    void shouldReturnAccessDeniedResponseWhenUserLacksRequiredRole() throws Exception {
        UserDetails userDetails = createUserDetails();

        when(jwtService.extractUsername("valid-token"))
                .thenReturn("drift_user");

        when(userDetailsService.loadUserByUsername("drift_user"))
                .thenReturn(userDetails);

        when(jwtService.validateToken(eq("valid-token"), any(UserDetails.class)))
                .thenReturn(true);

        mockMvc.perform(get("/test/admin")
                        .header("Authorization", "Bearer valid-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(326))
                .andExpect(jsonPath("$.businessErrorDescription").value("Access denied"))
                .andExpect(jsonPath("$.error").value("You do not have permission to access this resource"));
    }

    private UserDetails createUserDetails() {
        return User.withUsername("drift_user")
                .password("password")
                .roles("USER")
                .build();
    }

    @RestController
    public static class SecurityTestController {

        @GetMapping("/cars/{carId}")
        String publicEndpoint() {
            return "public";
        }

        @PostMapping("/payments/webhooks/stripe")
        String stripeWebhookEndpoint() {
            return "webhook";
        }

        @GetMapping("/cars/{carId}/private-owner-statistics")
        String privateCarEndpoint() {
            return "private";
        }

        @GetMapping("/test/protected")
        String protectedEndpoint() {
            return "protected";
        }

        @GetMapping("/test/admin")
        @PreAuthorize("hasRole('ADMIN')")
        String adminEndpoint() {
            return "admin";
        }
    }
}
