package com.coffeeshop.web.dto;

import com.coffeeshop.domain.Order;

import java.util.List;

public record PaymentResultResponse(String outcome, OrderResponse order) {

    public static PaymentResultResponse of(String outcome, Order order) {
        return new PaymentResultResponse(outcome, OrderResponse.from(order));
    }
}
