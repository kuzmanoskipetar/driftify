package com.driftify.exception.handler;

import com.driftify.exception.*;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.HashSet;
import java.util.Set;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ExceptionResponse> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.INVALID_ENUM.getCode())
                        .businessErrorDescription(ErrorCodes.INVALID_ENUM.getDescription())
                        .error("Invalid value provided. Check enum fields such as fuelType, transmission, or reason.")
                        .build()
                );
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ExceptionResponse> handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.DATE_UNAVAILABLE.getCode())
                        .businessErrorDescription(ErrorCodes.DATE_UNAVAILABLE.getDescription())
                        .error("One or more requested dates are already booked for this car")
                        .build()
                );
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
        Set<String> errors = new HashSet<>();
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
        String expectedType = ex.getRequiredType() != null
                ? ex.getRequiredType().getSimpleName()
                : "unknown";

        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.TYPE_MISMATCH.getCode())
                        .businessErrorDescription(ErrorCodes.TYPE_MISMATCH.getDescription())
                        .error("Invalid value '" + ex.getValue()
                                + "' for parameter '" + ex.getName()
                                + "' — expected type: " + expectedType)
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
    public ResponseEntity<ExceptionResponse> handleAccessDenied(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.UNAUTHORIZED.getCode())
                        .businessErrorDescription(ErrorCodes.UNAUTHORIZED.getDescription())
                        .error("You don't have permission to access this resource")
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
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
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
        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(ExceptionResponse.builder()
                        .businessErrorCode(ErrorCodes.ACCOUNT_DISABLED.getCode())
                        .businessErrorDescription(ErrorCodes.ACCOUNT_DISABLED.getDescription())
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
    public ResponseEntity<ExceptionResponse> handleMethodArgumentNotValidException(MethodArgumentNotValidException exp) {
        Set<String> errors = new HashSet<>();
        exp.getBindingResult().getAllErrors()
                .forEach(error -> errors.add(error.getDefaultMessage()));

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(
                        ExceptionResponse.builder()
                                .businessErrorCode(ErrorCodes.VALIDATION_ERROR.getCode())
                                .businessErrorDescription(ErrorCodes.VALIDATION_ERROR.getDescription())
                                .validationErrors(errors)
                                .build()
                );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ExceptionResponse> handleException(Exception exp) {
        exp.printStackTrace();
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(
                        ExceptionResponse.builder()
                                .businessErrorCode(ErrorCodes.NO_CODE.getCode())
                                .businessErrorDescription(ErrorCodes.NO_CODE.getDescription())
                                .error(exp.getMessage())
                                .build()
                );
    }
}

