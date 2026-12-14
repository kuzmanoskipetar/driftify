package com.driftify.exception.handler;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum ErrorCodes {

    UNEXPECTED_ERROR(0, HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred"),
    INCORRECT_CURRENT_PASSWORD(300, HttpStatus.BAD_REQUEST, "The current password provided is incorrect"),
    NEW_PASSWORD_DOES_NOT_MATCH(301, HttpStatus.BAD_REQUEST, "The new password does not match"),
    ACCOUNT_LOCKED(302, HttpStatus.FORBIDDEN, "This account has been temporarily locked"),
    ACCOUNT_DISABLED(303, HttpStatus.FORBIDDEN, "This account is disabled"),
    BAD_CREDENTIALS(304, HttpStatus.UNAUTHORIZED, "Invalid username or password"),
    EMAIL_ALREADY_EXISTS(305, HttpStatus.CONFLICT, "Email is already in use"),
    USERNAME_ALREADY_EXISTS(306, HttpStatus.CONFLICT, "Username is already taken"),
    ROLE_NOT_FOUND(307, HttpStatus.NOT_FOUND, "Role not found"),
    USER_NOT_FOUND(308, HttpStatus.NOT_FOUND, "User not found"),
    INVALID_ENUM(309, HttpStatus.BAD_REQUEST, "Invalid enum field value"),
    CAR_NOT_FOUND(310, HttpStatus.NOT_FOUND, "Car not found"),
    UNAUTHORIZED_OPERATION(311, HttpStatus.FORBIDDEN, "You do not have permission to perform this action"),
    INVALID_SORT_DIRECTION(312, HttpStatus.BAD_REQUEST, "Invalid sort direction provided"),
    INVALID_SORT_FIELD(313, HttpStatus.BAD_REQUEST, "Invalid sort field provided"),
    DATE_UNAVAILABLE(314, HttpStatus.CONFLICT, "Car is unavailable for selected dates"),
    INVALID_DATE_RANGE(315, HttpStatus.BAD_REQUEST, "Invalid date range provided"),
    SELF_RENTAL_NOT_ALLOWED(316, HttpStatus.BAD_REQUEST, "Cannot rent own car"),
    INVALID_RENTAL_PERIOD(317, HttpStatus.BAD_REQUEST, "Invalid rental period"),
    RENTAL_NOT_FOUND(318, HttpStatus.NOT_FOUND, "Rental not found"),
    UNAUTHORIZED_RENTAL_ACCESS(319, HttpStatus.FORBIDDEN, "Unauthorized rental access"),
    INVALID_STATUS_UPDATE(320, HttpStatus.BAD_REQUEST, "Invalid rental status update"),
    IMAGE_LIMIT_EXCEEDED(321, HttpStatus.BAD_REQUEST, "Image limit exceeded"),
    INVALID_IMAGE(322, HttpStatus.BAD_REQUEST, "Invalid image"),
    IMAGE_NOT_FOUND(323, HttpStatus.NOT_FOUND, "Image not found"),
    INVALID_OPERATION(324, HttpStatus.BAD_REQUEST, "Invalid operation"),
    DUPLICATE_RESOURCE(325, HttpStatus.CONFLICT, "Resource already exists"),
    ACCESS_DENIED(326, HttpStatus.FORBIDDEN, "Access denied"),
    RESOURCE_NOT_FOUND(327, HttpStatus.NOT_FOUND, "Resource not found"),
    TYPE_MISMATCH(328, HttpStatus.BAD_REQUEST, "Invalid parameter type"),
    INVALID_PRICE_RANGE(329, HttpStatus.BAD_REQUEST, "Invalid price range"),
    VALIDATION_ERROR(330, HttpStatus.BAD_REQUEST, "Validation failed"),
    INVALID_TRANSMISSION(331, HttpStatus.BAD_REQUEST, "Invalid transmission provided"),
    INVALID_FUEL_TYPE(332, HttpStatus.BAD_REQUEST, "Invalid fuel type provided"),
    AUTHENTICATION_REQUIRED(333, HttpStatus.UNAUTHORIZED, "Authentication is required"),
    INVALID_TOKEN(334, HttpStatus.UNAUTHORIZED, "Invalid or expired access token"),
    PHONE_NUMBER_ALREADY_EXISTS(335, HttpStatus.CONFLICT, "Phone number is already in use"),
    PAYMENT_PROVIDER_ERROR(336, HttpStatus.BAD_GATEWAY, "Payment provider is temporarily unavailable"),
    INVALID_PAYMENT_WEBHOOK(337, HttpStatus.BAD_REQUEST, "Invalid payment webhook"),
    INVALID_REQUEST_BODY(338, HttpStatus.BAD_REQUEST, "Invalid request body"),
    INVALID_REFRESH_TOKEN(339, HttpStatus.UNAUTHORIZED, "Invalid or expired refresh token"),
    LOGIN_RATE_LIMIT_EXCEEDED(340, HttpStatus.TOO_MANY_REQUESTS, "Too many login requests"),
    INVALID_EMAIL_VERIFICATION_TOKEN(341, HttpStatus.BAD_REQUEST, "Invalid or expired email verification token"),
    INVALID_PHONE_NUMBER(342, HttpStatus.BAD_REQUEST, "Invalid phone number"),
    INVALID_PASSWORD_RESET_TOKEN(343, HttpStatus.BAD_REQUEST, "Invalid or expired password reset token");

    private final int code;
    private final HttpStatus httpStatus;
    private final String description;


    ErrorCodes(int code, HttpStatus httpStatus, String description) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.description = description;
    }
}
