package com.coffeeshop.exception;

/** Stable machine-readable error identifiers from the shared contract. */
public final class ErrorCodes {

    public static final String INSUFFICIENT_STOCK = "INSUFFICIENT_STOCK";
    public static final String ORDER_NOT_PAID = "ORDER_NOT_PAID";
    public static final String IDEMPOTENCY_KEY_REUSED = "IDEMPOTENCY_KEY_REUSED";
    public static final String ITEM_NOT_FOUND = "ITEM_NOT_FOUND";
    public static final String ORDER_NOT_FOUND = "ORDER_NOT_FOUND";
    public static final String INVALID_REQUEST = "INVALID_REQUEST";

    private ErrorCodes() {
    }
}
