package com.store.management.exception;

/** Thrown when a stock decrease would make the quantity negative (HTTP 409). */
public class InsufficientStockException extends RuntimeException {

    private final int available;
    private final int requested;

    public InsufficientStockException(Long productId, int available, int requested) {
        super("Insufficient stock for product " + productId
                + ": available " + available + ", requested " + requested);
        this.available = available;
        this.requested = requested;
    }

    public int getAvailable() {
        return available;
    }

    public int getRequested() {
        return requested;
    }
}
