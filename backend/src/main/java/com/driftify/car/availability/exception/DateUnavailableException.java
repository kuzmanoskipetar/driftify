package com.driftify.car.availability.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class DateUnavailableException extends RuntimeException {
  public DateUnavailableException(String message) {
    super(message);
  }
}
