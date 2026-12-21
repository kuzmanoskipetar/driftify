package com.driftify.auth.security.config;

import com.driftify.exception.handler.ErrorCodes;
import com.driftify.exception.handler.ExceptionResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException authenticationException) throws IOException {

        ErrorCodes errorCode;

        if (authenticationException instanceof DisabledException) {
            errorCode = ErrorCodes.ACCOUNT_DISABLED;
        } else if (authenticationException instanceof BadCredentialsException) {
            errorCode = ErrorCodes.INVALID_TOKEN;
        } else {
            errorCode = ErrorCodes.AUTHENTICATION_REQUIRED;
        }

        ExceptionResponse errorResponse = ExceptionResponse.builder()
                .businessErrorCode(errorCode.getCode())
                .businessErrorDescription(errorCode.getDescription())
                .error(errorCode.getDescription())
                .build();

        response.setStatus(errorCode.getHttpStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");

        objectMapper.writeValue(response.getOutputStream(), errorResponse);
    }
}
