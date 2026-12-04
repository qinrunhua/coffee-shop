package com.coffeeshop.web.dto;

import com.coffeeshop.domain.Order;
import com.coffeeshop.domain.OrderLine;

import java.time.Instant;
import java.util.List;

/** Receipt returned only for PAID orders. */
public record ReceiptResponse(
        String orderNumber,
        String customerName,
        String currency,
        long subtotalMinor,
        long discountMinor,
        long totalMinor,
        Instant paidAt,
        List<ReceiptLine> lines) {

    public static ReceiptResponse from(Order order) {
        List<ReceiptLine> lines = order.getLines().stream()
                .map(ReceiptLine::from)
                .toList();
        return new ReceiptResponse(
                order.getOrderNumber(),
                order.getCustomerName(),
                order.getCurrency(),
                order.getSubtotalMinor(),
                order.getDiscountMinor(),
                order.getTotalMinor(),
                order.getPaidAt(),
                lines);
    }

    public record ReceiptLine(
            String itemId,
            String name,
            long unitPriceMinor,
            int quantity,
            long lineTotalMinor) {
        public static ReceiptLine from(OrderLine line) {
            return new ReceiptLine(
                    line.getItemId(), line.getName(), line.getUnitPriceMinor(),
                    line.getQuantity(), line.getLineTotalMinor());
        }
    }
}
