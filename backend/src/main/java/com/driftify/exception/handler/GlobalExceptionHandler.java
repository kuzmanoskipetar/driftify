package com.driftify.exception.handler;

import com.driftify.exception.*;
import com.driftify.car.availability.exception.DateUnavailableException;
import com.driftify.car.availability.exception.InvalidDateRangeException;
import com.driftify.car.listing.exception.CarNotFoundException;
import com.driftify.car.listing.exception.InvalidFuelTypeException;
import com.driftify.car.listing.exception.InvalidSortDirectionException;
import com.driftify.car.listing.exception.InvalidSortFieldException;
import com.driftify.car.listing.exception.InvalidTransmissionException;
import com.driftify.car.image.exception.ImageLimitExceededException;
import com.driftify.car.image.exception.ImageNotFoundException;
import com.driftify.car.image.exception.InvalidImageException;
import com.driftify.car.search.exception.InvalidPriceRangeException;
import com.driftify.auth.email.exception.InvalidEmailVerificationTokenException;
import com.driftify.auth.exception.EmailAlreadyExistsException;
import com.driftify.auth.exception.NewPasswordDoesNotMatchException;
import com.driftify.auth.exception.RoleNotFoundException;
import com.driftify.auth.exception.UsernameAlreadyExistsException;
import com.driftify.auth.login.ratelimit.exception.LoginRateLimitExceededException;
import com.driftify.auth.passwordchange.exception.IncorrectCurrentPasswordException;
import com.driftify.auth.passwordreset.exception.InvalidPasswordResetTokenException;
import com.driftify.auth.refreshtoken.exception.InvalidRefreshTokenException;
import com.driftify.payment.exception.InvalidPaymentWebhookException;
import com.driftify.payment.exception.PaymentProviderException;
import com.driftify.rental.exception.*;
import com.driftify.user.exception.InvalidPhoneNumberException;
import com.driftify.user.exception.UserNotFoundException;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.PropertyAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(InvalidPasswordResetTokenException.class)
    public ResponseEntity<ExceptionResponse> handleInvalidPasswordResetToken(
            InvalidPasswordResetTokenException exception
    ) {
        ErrorCodes errorCode = ErrorCodes.INVALID_PASSWORD_RESET_TOKEN;

        return ResponseEntity.status(errorCode.getHttpStatus())
                .body(ExceptionResponse.builder()
                        .businessErrorCode(errorCode.getCode())
                        .businessErrorDescription(errorCode.getDescription())
                        .error(errorCode.getDescription())
                        .build()
                );
    }

    @ExceptionHandler(InvalidEmailVerificationTokenException.class)
    public ResponseEntity<ExceptionResponse> handleInvalidEmailVerificationToken(
            InvalidEmailVerificationTokenException exception
    ) {
        ErrorCodes errorCode = ErrorCodes.INVALID_EMAIL_VERIFICATION_TOKEN;

        return ResponseEntity.status(errorCode.getHttpStatus())
                .body(ExceptionResponse.builder()
                        .businessErrorCode(errorCode.getCode())
                        .businessErrorDescription(errorCode.getDescription())
                        .error(errorCode.getDescription())
                        .build()
                );
    }

    @ExceptionHandler(LoginRateLimitExceededException.class)
    public ResponseEntity<ExceptionResponse> handleLoginRateLimitExceeded(
            LoginRateLimitExceededException exception
    ) {
        ErrorCodes errorCode = ErrorCodes.LOGIN_RATE_LIMIT_EXCEEDED;

        return ResponseEntity.status(errorCode.getHttpStatus())
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(exception.getRetryAfterSeconds()))
                .body(ExceptionResponse.builder()
                        .businessErrorCode(errorCode.getCode())
                        .businessErrorDescription(errorCode.getDescription())
                        .error(errorCode.getDescription())
                        .build()
                );
    }

    @ExceptionHandler(IncorrectCurrentPasswordException.class)
    public ResponseEntity<ExceptionResponse> handleIncorrectCurrentPassword(IncorrectCurrentPasswordException exception) {
        ErrorCodes errorCode = ErrorCodes.INCORRECT_CURRENT_PASSWORD;

        return ResponseEntity.status(errorCode.getHttpStatus())
                .body(ExceptionResponse.builder()
                        .businessErrorCode(errorCode.getCode())
                        .businessErrorDescription(errorCode.getDescription())
                        .error(exception.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(NewPasswordDoesNotMatchException.class)
    public ResponseEntity<ExceptionResponse> handleNewPasswordDoesNotMatch(NewPasswordDoesNotMatchException exception) {
        ErrorCodes errorCode = ErrorCodes.NEW_PASSWORD_DOES_NOT_MATCH;

        return ResponseEntity.status(errorCode.getHttpStatus())
                .body(ExceptionResponse.builder()
                        .businessErrorCode(errorCode.getCode())
                        .businessErrorDescription(errorCode.getDescription())
                        .error(exception.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(InvalidRefreshTokenException.class)
    public ResponseEntity<ExceptionResponse> handleInvalidRefreshToken(InvalidRefreshTokenException exception) {
        ErrorCodes errorCode = ErrorCodes.INVALID_REFRESH_TOKEN;

        return ResponseEntity
                .status(errorCode.getHttpStatus())
                .body(ExceptionResponse.builder()
                        .businessErrorCode(errorCode.getCode())
                        .businessErrorDescription(errorCode.getDescription())
                        .error(errorCode.getDescription())
                        .build()
                );
    }

    @ExceptionHandler(InvalidTransmissionException.class)
    public ResponseEntity<ExceptionResponse> handleInvalidTransmission(InvalidTransmissionException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.INVALID_TRANSMISSION.getCode())
                        .businessErrorDescription(ErrorCodes.INVALID_TRANSMISSION.getDescription())
                        .error(ex.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(InvalidFuelTypeException.class)
    public ResponseEntity<ExceptionResponse> handleInvalidFuelType(InvalidFuelTypeException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.INVALID_FUEL_TYPE.getCode())
                        .businessErrorDescription(ErrorCodes.INVALID_FUEL_TYPE.getDescription())
                        .error(ex.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ExceptionResponse> handleHttpMessageNotReadable(HttpMessageNotReadableException ex) {
        Optional<InvalidFuelTypeException> fuelTypeException =
                findCause(ex, InvalidFuelTypeException.class);

        if (fuelTypeException.isPresent()) {
            return handleInvalidFuelType(fuelTypeException.get());
        }

        Optional<InvalidTransmissionException> transmissionException =
                findCause(ex, InvalidTransmissionException.class);

        if (transmissionException.isPresent()) {
            return handleInvalidTransmission(transmissionException.get());
        }

        Optional<InvalidFormatException> invalidFormatException =
                findCause(ex, InvalidFormatException.class);

        if (invalidFormatException.isPresent() && invalidFormatException.get().getTargetType().isEnum()) {
            return buildInvalidEnumResponse(invalidFormatException.get());
        }

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.INVALID_REQUEST_BODY.getCode())
                        .businessErrorDescription(ErrorCodes.INVALID_REQUEST_BODY.getDescription())
                        .error("The request body contains malformed or unreadable JSON.")
                        .build()
                );
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ExceptionResponse> handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        Optional<String> constraintName = findDatabaseConstraintName(ex);

        if (constraintName.isPresent()) {
            return switch (constraintName.get()) {
                case "uq_car_unavailable_date" ->
                        handleDateUnavailable(new DateUnavailableException("One or more requested dates are already booked for this car."));

                case "uq_car_images_one_primary_per_car" ->
                        handleDuplicateResource(new DuplicateResourceException("This car already has a primary image."));

                case "uq_car_review_rental" ->
                        handleDuplicateResource(new DuplicateResourceException("You have already reviewed this car rental."));

                case "uq_renter_review_rental" ->
                        handleDuplicateResource(new DuplicateResourceException("The renter has already been reviewed for this rental."));

                case "uq_owner_no_show_reports_rental" ->
                        handleDuplicateResource(new DuplicateResourceException("This rental already has an owner no-show report."));

                case "uq_users_username" ->
                        handleUsernameAlreadyExistsException(new UsernameAlreadyExistsException("Username is already taken."));

                case "uq_users_email" ->
                        handleEmailAlreadyExistsException(new EmailAlreadyExistsException("Email is already in use."));

                default -> buildGenericDataConflictResponse();
            };
        }

        return buildGenericDataConflictResponse();
    }

    @ExceptionHandler(InvalidPriceRangeException.class)
    public ResponseEntity<ExceptionResponse> handleInvalidPriceRange(InvalidPriceRangeException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.INVALID_PRICE_RANGE.getCode())
                        .businessErrorDescription(ErrorCodes.INVALID_PRICE_RANGE.getDescription())
                        .error(ex.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ExceptionResponse> handleConstraintViolation(ConstraintViolationException ex) {
        Set<String> errors = new LinkedHashSet<>();
        ex.getConstraintViolations()
                .forEach(constraintViolation -> {
                    String path = constraintViolation.getPropertyPath().toString();
                    String paramName = path.contains(".")
                            ? path.substring(path.lastIndexOf('.') + 1)
                            : path;

                    errors.add(paramName + ": " + constraintViolation.getMessage());
                });

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.VALIDATION_ERROR.getCode())
                        .businessErrorDescription(ErrorCodes.VALIDATION_ERROR.getDescription())
                        .validationErrors(errors)
                        .build()
                );
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ExceptionResponse> handleMethodArgumentTypeMismatch(MethodArgumentTypeMismatchException ex) {
        Optional<InvalidSortFieldException> sortFieldException =
                findCause(ex, InvalidSortFieldException.class);

        if (sortFieldException.isPresent()) {
            return handleInvalidSortField(sortFieldException.get());
        }

        Optional<InvalidSortDirectionException> sortDirectionException =
                findCause(ex, InvalidSortDirectionException.class);

        if (sortDirectionException.isPresent()) {
            return handleInvalidSortDirection(sortDirectionException.get());
        }

        String expectedType = ex.getRequiredType() != null
                ? ex.getRequiredType().getSimpleName()
                : "unknown";

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.TYPE_MISMATCH.getCode())
                        .businessErrorDescription(ErrorCodes.TYPE_MISMATCH.getDescription())
                        .error("Invalid value '" + ex.getValue()
                                + "' for parameter '" + ex.getName()
                                + "' - expected type: " + expectedType)
                        .build()
                );
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ExceptionResponse> handleResourceNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.RESOURCE_NOT_FOUND.getCode())
                        .businessErrorDescription(ErrorCodes.RESOURCE_NOT_FOUND.getDescription())
                        .error(ex.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ExceptionResponse> handleAccessDenied() {
        return ResponseEntity
                .status(ErrorCodes.ACCESS_DENIED.getHttpStatus())
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.ACCESS_DENIED.getCode())
                        .businessErrorDescription(ErrorCodes.ACCESS_DENIED.getDescription())
                        .error("You do not have permission to access this resource")
                        .build()
                );
    }

    @ExceptionHandler(DuplicateResourceException.class)
    public ResponseEntity<ExceptionResponse> handleDuplicateResource(DuplicateResourceException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.DUPLICATE_RESOURCE.getCode())
                        .businessErrorDescription(ErrorCodes.DUPLICATE_RESOURCE.getDescription())
                        .error(ex.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(InvalidOperationException.class)
    public ResponseEntity<ExceptionResponse> handleInvalidOperation(InvalidOperationException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.INVALID_OPERATION.getCode())
                        .businessErrorDescription(ErrorCodes.INVALID_OPERATION.getDescription())
                        .error(ex.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(PaymentProviderException.class)
    public ResponseEntity<ExceptionResponse> handlePaymentProviderFailure(PaymentProviderException exception, HttpServletRequest request) {
        log.error(
                "Payment provider failure while processing {} {}",
                request.getMethod(),
                request.getRequestURI(),
                exception
        );

        ErrorCodes errorCode = ErrorCodes.PAYMENT_PROVIDER_ERROR;

        return ResponseEntity
                .status(errorCode.getHttpStatus())
                .body(ExceptionResponse.builder()
                        .businessErrorCode(errorCode.getCode())
                        .businessErrorDescription(errorCode.getDescription())
                        .error(errorCode.getDescription())
                        .build()
                );
    }

    @ExceptionHandler(InvalidPaymentWebhookException.class)
    public ResponseEntity<ExceptionResponse> handleInvalidPaymentWebhook(InvalidPaymentWebhookException exception, HttpServletRequest request) {
        log.warn(
                "Invalid payment webhook received at {} {}",
                request.getMethod(),
                request.getRequestURI(),
                exception
        );

        ErrorCodes errorCode = ErrorCodes.INVALID_PAYMENT_WEBHOOK;

        return ResponseEntity
                .status(errorCode.getHttpStatus())
                .body(ExceptionResponse.builder()
                        .businessErrorCode(errorCode.getCode())
                        .businessErrorDescription(errorCode.getDescription())
                        .error(errorCode.getDescription())
                        .build()
                );
    }

    @ExceptionHandler(ImageNotFoundException.class)
    public ResponseEntity<ExceptionResponse> handleImageNotFound(ImageNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.IMAGE_NOT_FOUND.getCode())
                        .businessErrorDescription(ErrorCodes.IMAGE_NOT_FOUND.getDescription())
                        .error(ex.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(InvalidImageException.class)
    public ResponseEntity<ExceptionResponse> handleInvalidImage(InvalidImageException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.INVALID_IMAGE.getCode())
                        .businessErrorDescription(ErrorCodes.INVALID_IMAGE.getDescription())
                        .error(ex.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(ImageLimitExceededException.class)
    public ResponseEntity<ExceptionResponse> handleImageLimitExceeded(ImageLimitExceededException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.IMAGE_LIMIT_EXCEEDED.getCode())
                        .businessErrorDescription(ErrorCodes.IMAGE_LIMIT_EXCEEDED.getDescription())
                        .error(ex.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(InvalidStatusUpdateException.class)
    public ResponseEntity<ExceptionResponse> handleInvalidStatusUpdate(InvalidStatusUpdateException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.INVALID_STATUS_UPDATE.getCode())
                        .businessErrorDescription(ErrorCodes.INVALID_STATUS_UPDATE.getDescription())
                        .error(ex.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(UnauthorizedRentalAccessException.class)
    public ResponseEntity<ExceptionResponse> handleUnauthorizedRentalAccess(UnauthorizedRentalAccessException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.UNAUTHORIZED_RENTAL_ACCESS.getCode())
                        .businessErrorDescription(ErrorCodes.UNAUTHORIZED_RENTAL_ACCESS.getDescription())
                        .error(ex.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(RentalNotFoundException.class)
    public ResponseEntity<ExceptionResponse> handleRentalNotFound(RentalNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.RENTAL_NOT_FOUND.getCode())
                        .businessErrorDescription(ErrorCodes.RENTAL_NOT_FOUND.getDescription())
                        .error(ex.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(InvalidRentalPeriodException.class)
    public ResponseEntity<ExceptionResponse> handleInvalidRentalPeriod(InvalidRentalPeriodException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.INVALID_RENTAL_PERIOD.getCode())
                        .businessErrorDescription(ErrorCodes.INVALID_RENTAL_PERIOD.getDescription())
                        .error(ex.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(SelfRentalNotAllowedException.class)
    public ResponseEntity<ExceptionResponse> handleSelfRental(SelfRentalNotAllowedException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.SELF_RENTAL_NOT_ALLOWED.getCode())
                        .businessErrorDescription(ErrorCodes.SELF_RENTAL_NOT_ALLOWED.getDescription())
                        .error(ex.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(InvalidDateRangeException.class)
    public ResponseEntity<ExceptionResponse> handleInvalidDateRange(InvalidDateRangeException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.INVALID_DATE_RANGE.getCode())
                        .businessErrorDescription(ErrorCodes.INVALID_DATE_RANGE.getDescription())
                        .error(ex.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(DateUnavailableException.class)
    public ResponseEntity<ExceptionResponse> handleDateUnavailable(DateUnavailableException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.DATE_UNAVAILABLE.getCode())
                        .businessErrorDescription(ErrorCodes.DATE_UNAVAILABLE.getDescription())
                        .error(ex.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(InvalidSortFieldException.class)
    public ResponseEntity<ExceptionResponse> handleInvalidSortField(InvalidSortFieldException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.INVALID_SORT_FIELD.getCode())
                        .businessErrorDescription(ErrorCodes.INVALID_SORT_FIELD.getDescription())
                        .error(ex.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(InvalidSortDirectionException.class)
    public ResponseEntity<ExceptionResponse> handleInvalidSortDirection(InvalidSortDirectionException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.INVALID_SORT_DIRECTION.getCode())
                        .businessErrorDescription(ErrorCodes.INVALID_SORT_DIRECTION.getDescription())
                        .error(ex.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(UnauthorizedOperationException.class)
    public ResponseEntity<ExceptionResponse> handleUnauthorizedOperationException(UnauthorizedOperationException exp) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.UNAUTHORIZED_OPERATION.getCode())
                        .businessErrorDescription(ErrorCodes.UNAUTHORIZED_OPERATION.getDescription())
                        .error(exp.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(CarNotFoundException.class)
    public ResponseEntity<ExceptionResponse> handleCarNotFoundException(CarNotFoundException exp) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.CAR_NOT_FOUND.getCode())
                        .businessErrorDescription(ErrorCodes.CAR_NOT_FOUND.getDescription())
                        .error(exp.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ExceptionResponse> handleUserNotFoundException(UserNotFoundException exp) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.USER_NOT_FOUND.getCode())
                        .businessErrorDescription(ErrorCodes.USER_NOT_FOUND.getDescription())
                        .error(exp.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(EmailAlreadyExistsException.class)
    public ResponseEntity<ExceptionResponse> handleEmailAlreadyExistsException(EmailAlreadyExistsException exp) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.EMAIL_ALREADY_EXISTS.getCode())
                        .businessErrorDescription(ErrorCodes.EMAIL_ALREADY_EXISTS.getDescription())
                        .error(exp.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(UsernameAlreadyExistsException.class)
    public ResponseEntity<ExceptionResponse> handleUsernameAlreadyExistsException(UsernameAlreadyExistsException exp) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.USERNAME_ALREADY_EXISTS.getCode())
                        .businessErrorDescription(ErrorCodes.USERNAME_ALREADY_EXISTS.getDescription())
                        .error(exp.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(InvalidPhoneNumberException.class)
    public ResponseEntity<ExceptionResponse> handleInvalidPhoneNumberException(InvalidPhoneNumberException exception) {
        ErrorCodes errorCode = ErrorCodes.INVALID_PHONE_NUMBER;

        return ResponseEntity.status(errorCode.getHttpStatus())
                .body(ExceptionResponse.builder()
                        .businessErrorCode(errorCode.getCode())
                        .businessErrorDescription(errorCode.getDescription())
                        .error(exception.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(RoleNotFoundException.class)
    public ResponseEntity<ExceptionResponse> handleRoleNotFoundException(RoleNotFoundException exp) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.ROLE_NOT_FOUND.getCode())
                        .businessErrorDescription(ErrorCodes.ROLE_NOT_FOUND.getDescription())
                        .error(exp.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(LockedException.class)
    public ResponseEntity<ExceptionResponse> handleLockedException(LockedException exp) {
        return ResponseEntity.status(ErrorCodes.ACCOUNT_LOCKED.getHttpStatus())
                .body(
                        ExceptionResponse.builder()
                                .businessErrorCode(ErrorCodes.ACCOUNT_LOCKED.getCode())
                                .businessErrorDescription(ErrorCodes.ACCOUNT_LOCKED.getDescription())
                                .error(exp.getMessage())
                                .build()
                );
    }

    @ExceptionHandler(DisabledException.class)
    public ResponseEntity<ExceptionResponse> handleDisabledException(DisabledException exp) {
        ErrorCodes errorCode = ErrorCodes.ACCOUNT_DISABLED;

        return ResponseEntity
                .status(errorCode.getHttpStatus())
                .body(ExceptionResponse.builder()
                        .businessErrorCode(errorCode.getCode())
                        .businessErrorDescription(errorCode.getDescription())
                        .error(exp.getMessage())
                        .build()
                );
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ExceptionResponse> handleBadCredentialsException(BadCredentialsException exp) {
        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(
                        ExceptionResponse.builder()
                                .businessErrorCode(ErrorCodes.BAD_CREDENTIALS.getCode())
                                .businessErrorDescription(ErrorCodes.BAD_CREDENTIALS.getDescription())
                                .error(exp.getMessage())
                                .build()
                );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ExceptionResponse> handleMethodArgumentNotValidException(MethodArgumentNotValidException ex) {
        Optional<RuntimeException> enumConversionException = findEnumConversionException(ex);

        if (enumConversionException.isPresent()) {
            RuntimeException conversionException = enumConversionException.get();

            if (conversionException instanceof InvalidFuelTypeException invalidFuelType) {
                return handleInvalidFuelType(invalidFuelType);
            }

            if (conversionException instanceof InvalidTransmissionException invalidTransmission) {
                return handleInvalidTransmission(invalidTransmission);
            }
        }

        Set<String> errors = new LinkedHashSet<>();

        ex.getBindingResult()
                .getAllErrors()
                .forEach(error -> errors.add(formatValidationError(error)));

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.VALIDATION_ERROR.getCode())
                        .businessErrorDescription(ErrorCodes.VALIDATION_ERROR.getDescription())
                        .validationErrors(errors)
                        .build()
                );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ExceptionResponse> handleUnexpectedException(Exception exception, HttpServletRequest request) {
        log.error(
                "Unhandled exception while processing {} {}", request.getMethod(), request.getRequestURI(),
                exception
        );

        ErrorCodes errorCode = ErrorCodes.UNEXPECTED_ERROR;

        return ResponseEntity
                .status(errorCode.getHttpStatus())
                .body(
                        ExceptionResponse.builder()
                                .businessErrorCode(errorCode.getCode())
                                .businessErrorDescription(errorCode.getDescription())
                                .error(errorCode.getDescription())
                                .build()
                );
    }

    private Optional<String> findDatabaseConstraintName(DataIntegrityViolationException exception) {
        return findCause(exception, org.hibernate.exception.ConstraintViolationException.class)
                .map(org.hibernate.exception.ConstraintViolationException::getConstraintName);
    }

    private String formatValidationError(ObjectError error) {
        if (error instanceof FieldError fieldError) {
            return fieldError.getField() + ": " + fieldError.getDefaultMessage();
        }

        return error.getDefaultMessage();
    }

    private ResponseEntity<ExceptionResponse> buildGenericDataConflictResponse() {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.DUPLICATE_RESOURCE.getCode())
                        .businessErrorDescription(ErrorCodes.DUPLICATE_RESOURCE.getDescription())
                        .error("The request conflicts with existing data.")
                        .build()
                );
    }

    private ResponseEntity<ExceptionResponse> buildInvalidEnumResponse(InvalidFormatException exception) {
        String fieldName = exception.getPath().isEmpty()
                ? "unknown"
                : exception.getPath().get(exception.getPath().size() - 1).getFieldName();

        String supportedValues = Arrays.stream(exception.getTargetType().getEnumConstants())
                .map(Object::toString)
                .collect(Collectors.joining(", "));

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.INVALID_ENUM.getCode())
                        .businessErrorDescription(ErrorCodes.INVALID_ENUM.getDescription())
                        .error("Invalid value '" + exception.getValue()
                                + "' for field '" + fieldName
                                + "'. Supported values are: " + supportedValues + ".")
                        .build()
                );
    }

    private Optional<RuntimeException> findEnumConversionException(MethodArgumentNotValidException ex) {
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            if (!fieldError.isBindingFailure()
                    || !fieldError.contains(PropertyAccessException.class)) {
                continue;
            }

            PropertyAccessException propertyAccessException =
                    fieldError.unwrap(PropertyAccessException.class);

            Optional<InvalidFuelTypeException> fuelTypeException =
                    findCause(propertyAccessException, InvalidFuelTypeException.class);

            if (fuelTypeException.isPresent()) {
                return Optional.of(fuelTypeException.get());
            }

            Optional<InvalidTransmissionException> transmissionException =
                    findCause(propertyAccessException, InvalidTransmissionException.class);

            if (transmissionException.isPresent()) {
                return Optional.of(transmissionException.get());
            }
        }

        return Optional.empty();
    }

    private <T extends Throwable> Optional<T> findCause(Throwable throwable, Class<T> expectedType) {
        Throwable current = throwable;

        while (current != null) {
            if (expectedType.isInstance(current)) {
                return Optional.of(expectedType.cast(current));
            }

            current = current.getCause();
        }

        return Optional.empty();
    }
}

