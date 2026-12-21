package com.driftify.auth.security.config;

import com.driftify.auth.security.filter.JwtFilter;
import com.driftify.auth.service.JwtService;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = SecurityFilterChainIntegrationTest.SecurityTestController.class)
@Import({
        SecurityConfig.class,
        CorsConfig.class,
        JwtFilter.class,
        JwtAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        SecurityFilterChainIntegrationTest.SecurityTestController.class,
})
class SecurityFilterChainIntegrationTest {

    private static final String ALLOWED_ORIGIN = "http://localhost:5173";
    private static final String CONTENT_SECURITY_POLICY = "default-src 'self'; " +
            "script-src 'self'; " +
            "style-src 'self' 'unsafe-inline'; " +
            "img-src 'self' data:; " +
            "font-src 'self'; " +
            "connect-src 'self'; " +
            "object-src 'none'; " +
            "base-uri 'self'; " +
            "frame-ancestors 'none'; " +
            "form-action 'self'";
    private static final String PERMISSIONS_POLICY =
            "camera=(), microphone=(), geolocation=()";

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
    void shouldAllowHealthCheckWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(content().string("healthy"));

        verifyNoInteractions(jwtService, userDetailsService);
    }

    @Test
    void shouldRejectMetricsRequestWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/actuator/metrics"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.businessErrorCode").value(333))
                .andExpect(jsonPath("$.businessErrorDescription").value("Authentication is required"))
                .andExpect(jsonPath("$.error").value("Authentication is required"));

        verifyNoInteractions(jwtService, userDetailsService);
    }

    @Test
    void shouldRejectMetricsRequestFromNonAdminUser() throws Exception {
        UserDetails userDetails = createUserDetails();

        prepareAuthentication(userDetails);

        mockMvc.perform(get("/actuator/metrics")
                        .header("Authorization", "Bearer valid-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(326))
                .andExpect(jsonPath("$.businessErrorDescription").value("Access denied"))
                .andExpect(jsonPath("$.error").value("You do not have permission to access this resource"));
    }

    @Test
    void shouldAllowMetricsRequestFromAdminUser() throws Exception {
        UserDetails userDetails = User.withUsername("drift_admin")
                .password("password")
                .roles("ADMIN")
                .build();

        prepareAuthentication(userDetails);

        mockMvc.perform(get("/actuator/metrics")
                        .header("Authorization", "Bearer valid-token"))
                .andExpect(status().isOk())
                .andExpect(content().string("metrics"));
    }

    @Test
    void shouldAllowPreflightRequestFromConfiguredOrigin() throws Exception {
        mockMvc.perform(options("/test/protected")
                        .header("Origin", ALLOWED_ORIGIN)
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", ALLOWED_ORIGIN))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"))
                .andExpect(header().string(
                        "Access-Control-Allow-Methods",
                        "GET,POST,PUT,PATCH,DELETE,OPTIONS"
                ));

        verifyNoInteractions(jwtService, userDetailsService);
    }

    @Test
    void shouldRejectPreflightRequestFromUntrustedOrigin() throws Exception {
        mockMvc.perform(options("/test/protected")
                        .header("Origin", "https://malicious.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(jwtService, userDetailsService);
    }

    @Test
    void shouldReturnHardenedBrowserSecurityHeaders() throws Exception {
        mockMvc.perform(get("/cars/42"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string("Permissions-Policy", PERMISSIONS_POLICY))
                .andExpect(header().string("Content-Security-Policy", CONTENT_SECURITY_POLICY));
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
    void shouldRejectAccessTokenWhenAccountIsNotVerified() throws Exception {
        UserDetails userDetails = User.withUsername("drift_user")
                .password("password")
                .roles("USER")
                .disabled(true)
                .build();

        when(jwtService.extractUsername("valid-token"))
                .thenReturn("drift_user");

        when(userDetailsService.loadUserByUsername("drift_user"))
                .thenReturn(userDetails);

        when(jwtService.validateToken(eq("valid-token"), any(UserDetails.class)))
                .thenReturn(true);

        mockMvc.perform(get("/test/protected")
                        .header("Authorization", "Bearer valid-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.businessErrorCode").value(303))
                .andExpect(jsonPath("$.businessErrorDescription").value("This account is disabled"))
                .andExpect(jsonPath("$.error").value("This account is disabled"));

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

    private void prepareAuthentication(UserDetails userDetails) {
        when(jwtService.extractUsername("valid-token"))
                .thenReturn(userDetails.getUsername());

        when(userDetailsService.loadUserByUsername(userDetails.getUsername()))
                .thenReturn(userDetails);

        when(jwtService.validateToken(eq("valid-token"), any(UserDetails.class)))
                .thenReturn(true);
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

        @GetMapping("/actuator/health")
        String healthEndpoint() {
            return "healthy";
        }

        @GetMapping("/actuator/metrics")
        String metricsEndpoint() {
            return "metrics";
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
