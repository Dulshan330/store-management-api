package com.store.management.exception;

/** Thrown when a unique value (SKU, category name) is already in use (HTTP 409). */
public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}
