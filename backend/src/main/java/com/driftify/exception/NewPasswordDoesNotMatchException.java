package com.driftify.exception;

public class NewPasswordDoesNotMatchException extends RuntimeException {

    public NewPasswordDoesNotMatchException(String message) {
        super(message);
    }
}
