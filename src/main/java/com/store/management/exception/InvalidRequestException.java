package com.store.management.exception;

/** Thrown for business-rule violations caused by the client's input (HTTP 400). */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
