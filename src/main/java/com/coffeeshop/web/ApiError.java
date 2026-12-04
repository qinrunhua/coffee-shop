package com.coffeeshop.web;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Unified machine-readable error body: {@code {code, message, details?}}. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(String code, String message, Object details) {

    public ApiError(String code, String message) {
        this(code, message, null);
    }
}
