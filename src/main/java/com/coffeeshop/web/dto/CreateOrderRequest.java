package com.coffeeshop.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateOrderRequest(
        @NotBlank @Size(min = 1, max = 80) String customerName,
        @NotEmpty @Size(max = 50) List<@Valid OrderItemRequest> items) {

    public record OrderItemRequest(
            @NotBlank String itemId,
            @NotNull @Min(1) @Max(20) Integer quantity) {
    }
}
