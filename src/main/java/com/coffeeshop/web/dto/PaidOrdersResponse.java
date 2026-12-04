package com.coffeeshop.web.dto;

import com.coffeeshop.domain.Order;

import java.util.List;

public record PaidOrdersResponse(List<OrderResponse> orders) {

    public static PaidOrdersResponse from(List<Order> orders) {
        return new PaidOrdersResponse(orders.stream().map(OrderResponse::from).toList());
    }
}
