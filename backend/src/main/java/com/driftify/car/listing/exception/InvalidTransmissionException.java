package com.driftify.car.listing.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class InvalidTransmissionException extends RuntimeException {
    public InvalidTransmissionException(String message) {
        super(message);
    }
}
