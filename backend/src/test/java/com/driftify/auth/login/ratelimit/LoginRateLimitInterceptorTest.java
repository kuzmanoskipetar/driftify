package com.driftify.auth.login.ratelimit;

import com.driftify.auth.login.ratelimit.exception.LoginRateLimitExceededException;
import com.driftify.auth.login.ratelimit.LoginRateLimitDecision;
import com.driftify.auth.login.ratelimit.LoginRateLimiter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoginRateLimitInterceptorTest {

    private static final String CLIENT_ADDRESS = "192.0.2.10";

    @Mock
    private LoginRateLimiter loginRateLimiter;

    @InjectMocks
    private LoginRateLimitInterceptor loginRateLimitInterceptor;

    @Test
    void shouldAllowAuthenticationRequestWithinRateLimit() {
        MockHttpServletRequest request = createRequest("POST");

        when(loginRateLimiter.checkRequest(CLIENT_ADDRESS))
                .thenReturn(LoginRateLimitDecision.permitted());

        boolean allowed = loginRateLimitInterceptor.preHandle(
                request,
                new MockHttpServletResponse(),
                new Object()
        );

        assertTrue(allowed);

        verify(loginRateLimiter).checkRequest(CLIENT_ADDRESS);
    }

    @Test
    void shouldRejectAuthenticationRequestOutsideRateLimit() {
        MockHttpServletRequest request = createRequest("POST");

        when(loginRateLimiter.checkRequest(CLIENT_ADDRESS))
                .thenReturn(LoginRateLimitDecision.rejected(42));

        LoginRateLimitExceededException exception = assertThrows(
                LoginRateLimitExceededException.class,
                () -> loginRateLimitInterceptor.preHandle(
                        request,
                        new MockHttpServletResponse(),
                        new Object()
                )
        );

        assertEquals(42, exception.getRetryAfterSeconds());
    }

    @Test
    void shouldIgnoreCorsPreflightRequest() {
        MockHttpServletRequest request = createRequest("OPTIONS");

        boolean allowed = loginRateLimitInterceptor.preHandle(
                request,
                new MockHttpServletResponse(),
                new Object()
        );

        assertTrue(allowed);

        verifyNoInteractions(loginRateLimiter);
    }

    private MockHttpServletRequest createRequest(String method) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/auth/authenticate");
        request.setRemoteAddr(CLIENT_ADDRESS);

        return request;
    }
}
