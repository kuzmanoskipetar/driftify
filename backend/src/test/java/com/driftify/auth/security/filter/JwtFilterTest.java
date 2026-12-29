package com.driftify.auth.security.filter;

import com.driftify.auth.security.config.JwtAuthenticationEntryPoint;
import com.driftify.auth.service.JwtService;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtFilterTest {

    @Mock
    private JwtService jwtService;

    @Mock
    private UserDetailsService userDetailsService;

    @Mock
    private JwtAuthenticationEntryPoint authenticationEntryPoint;

    @Mock
    private FilterChain filterChain;

    @InjectMocks
    private JwtFilter jwtFilter;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldRejectInvalidTokenWithoutContinuingFilterChain() throws Exception {
        MockHttpServletRequest request = authenticatedRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        when(jwtService.extractUsername("access-token"))
                .thenThrow(new JwtException("Invalid token"));

        jwtFilter.doFilterInternal(request, response, filterChain);

        verify(authenticationEntryPoint).commence(eq(request), eq(response), any(BadCredentialsException.class));
        verifyNoInteractions(filterChain, userDetailsService);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void shouldNotTreatDownstreamArgumentFailureAsInvalidToken() throws Exception {
        assertDownstreamFailurePropagates(new IllegalArgumentException("Invalid business argument"));
    }

    @Test
    void shouldNotInterceptDownstreamAuthenticationFailure() throws Exception {
        assertDownstreamFailurePropagates(new BadCredentialsException("Downstream authentication failed"));
    }

    private void assertDownstreamFailurePropagates(RuntimeException failure) throws Exception {
        MockHttpServletRequest request = authenticatedRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        UserDetails user = User.withUsername("renter").password("unused").authorities("ROLE_USER").build();

        when(jwtService.extractUsername("access-token"))
                .thenReturn("renter");
        when(userDetailsService.loadUserByUsername("renter"))
                .thenReturn(user);
        when(jwtService.validateToken("access-token", user))
                .thenReturn(true);
        doThrow(failure).when(filterChain).doFilter(request, response);

        RuntimeException actual = assertThrows(RuntimeException.class,
                () -> jwtFilter.doFilterInternal(request, response, filterChain));

        assertSame(failure, actual);
        assertSame(user, SecurityContextHolder.getContext().getAuthentication().getPrincipal());
        verifyNoInteractions(authenticationEntryPoint);
    }

    private MockHttpServletRequest authenticatedRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer access-token");

        return request;
    }
}
