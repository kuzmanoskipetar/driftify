package com.driftify.car.listing.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class InvalidSortDirectionException extends RuntimeException {
    public InvalidSortDirectionException(String message) {
        super(message);
    }
}
