package com.coffeeshop.web.dto;

import jakarta.validation.constraints.NotNull;

public record MockPaymentRequest(@NotNull Outcome outcome) {

    public enum Outcome {
        APPROVE,
        DECLINE
    }
}
