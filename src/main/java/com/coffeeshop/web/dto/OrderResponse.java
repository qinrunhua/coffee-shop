package com.coffeeshop.web.dto;

import com.coffeeshop.domain.Order;
import com.coffeeshop.domain.OrderLine;

import java.time.Instant;
import java.util.List;

public record OrderResponse(
        String id,
        String orderNumber,
        String customerName,
        String status,
        String currency,
        List<OrderLineResponse> lines,
        long subtotalMinor,
        long discountMinor,
        long totalMinor,
        Instant createdAt,
        Instant paidAt) {

    public static OrderResponse from(Order order) {
        List<OrderLineResponse> lines = order.getLines().stream()
                .map(OrderLineResponse::from)
                .toList();
        return new OrderResponse(
                order.getId().toString(),
                order.getOrderNumber(),
                order.getCustomerName(),
                order.getStatus().name(),
                order.getCurrency(),
                lines,
                order.getSubtotalMinor(),
                order.getDiscountMinor(),
                order.getTotalMinor(),
                order.getCreatedAt(),
                order.getPaidAt());
    }

    public record OrderLineResponse(
            String itemId,
            String name,
            long unitPriceMinor,
            int quantity,
            long lineTotalMinor) {

        public static OrderLineResponse from(OrderLine line) {
            return new OrderLineResponse(
                    line.getItemId(),
                    line.getName(),
                    line.getUnitPriceMinor(),
                    line.getQuantity(),
                    line.getLineTotalMinor());
        }
    }
}
