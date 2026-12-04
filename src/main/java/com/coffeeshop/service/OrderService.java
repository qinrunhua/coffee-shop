package com.coffeeshop.service;

import com.coffeeshop.domain.MenuItem;
import com.coffeeshop.domain.Order;
import com.coffeeshop.domain.OrderLine;
import com.coffeeshop.domain.OrderStatus;
import com.coffeeshop.exception.ApiException;
import com.coffeeshop.exception.ErrorCodes;
import com.coffeeshop.repository.IdempotencyRecord;
import com.coffeeshop.repository.IdempotencyRecordRepository;
import com.coffeeshop.repository.MenuItemRepository;
import com.coffeeshop.repository.OrderRepository;
import com.coffeeshop.web.dto.CreateOrderRequest;
import com.coffeeshop.web.dto.MockPaymentRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final MenuItemRepository menuItemRepository;
    private final IdempotencyRecordRepository idempotencyRecordRepository;
    private final PricingService pricingService;
    private final OrderNumberGenerator orderNumberGenerator;

    public OrderService(OrderRepository orderRepository,
                        MenuItemRepository menuItemRepository,
                        IdempotencyRecordRepository idempotencyRecordRepository,
                        PricingService pricingService,
                        OrderNumberGenerator orderNumberGenerator) {
        this.orderRepository = orderRepository;
        this.menuItemRepository = menuItemRepository;
        this.idempotencyRecordRepository = idempotencyRecordRepository;
        this.pricingService = pricingService;
        this.orderNumberGenerator = orderNumberGenerator;
    }

    /**
     * Create an order with idempotency. Same key + same payload replays the
     * original order; same key + different payload returns a 409 conflict.
     * A unique constraint on the key guards against concurrent duplicate
     * creation: the losing insert throws and we recover the winner's order.
     */
    @Transactional
    public Order createOrder(CreateOrderRequest request, String idempotencyKey) {
        validateIdempotencyKey(idempotencyKey);
        String payloadHash = sha256(canonical(request));

        var existing = idempotencyRecordRepository.findByKey(idempotencyKey);
        if (existing.isPresent()) {
            IdempotencyRecord record = existing.get();
            if (!record.getPayloadHash().equals(payloadHash)) {
                throw ApiException.conflict(
                        ErrorCodes.IDEMPOTENCY_KEY_REUSED,
                        "Key has already been used with a different request body.");
            }
            return initialize(record.getOrder());
        }

        PricingService.PriceSnapshot price = pricingService.price(request);

        Order order = new Order(
                orderNumberGenerator.next(),
                request.customerName(),
                "USD",
                price.subtotalMinor(),
                price.discountMinor(),
                price.totalMinor());

        Map<String, MenuItem> menuItems = menuItemRepository.findAll().stream()
                .collect(Collectors.toMap(MenuItem::getItemId, Function.identity()));

        for (CreateOrderRequest.OrderItemRequest item : request.items()) {
            MenuItem menuItem = menuItems.get(item.itemId());
            order.addLine(new OrderLine(
                    item.itemId(),
                    menuItem.getName(),
                    menuItem.getPriceMinor(),
                    item.quantity()));
        }

        orderRepository.save(order);
        idempotencyRecordRepository.save(new IdempotencyRecord(idempotencyKey, payloadHash, order));
        return initialize(order);
    }

    /**
     * Force-initialize the lazy lines collection while the Hibernate session is
     * still open, so DTO mapping in the controller never trips a
     * LazyInitializationException (open-in-view is disabled).
     */
    private Order initialize(Order order) {
        order.getLines().size();
        return order;
    }

    @Transactional
    public Order simulatePayment(UUID orderId, MockPaymentRequest request, String idempotencyKey) {
        validateIdempotencyKey(idempotencyKey);
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> ApiException.notFound(ErrorCodes.ORDER_NOT_FOUND, "Order not found"));

        if (request.outcome() == MockPaymentRequest.Outcome.DECLINE) {
            // Non-destructive: order stays PENDING_PAYMENT, no stock change.
            return initialize(order);
        }

        if (order.isPaid()) {
            // Idempotent re-approval: no further stock deduction.
            return initialize(order);
        }

        // Atomically deduct stock for every line; a row count of 0 means
        // insufficient stock, and we roll back the whole transaction.
        for (OrderLine line : order.getLines()) {
            int updated = menuItemRepository.decrementStock(line.getItemId(), line.getQuantity());
            if (updated == 0) {
                throw ApiException.conflict(
                        ErrorCodes.INSUFFICIENT_STOCK,
                        "Requested quantity is not available.");
            }
        }

        order.markPaid(Instant.now());
        return initialize(orderRepository.save(order));
    }

    @Transactional(readOnly = true)
    public Order getOrder(UUID orderId) {
        return initialize(orderRepository.findById(orderId)
                .orElseThrow(() -> ApiException.notFound(ErrorCodes.ORDER_NOT_FOUND, "Order not found")));
    }

    @Transactional(readOnly = true)
    public Order getReceipt(UUID orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> ApiException.notFound(ErrorCodes.ORDER_NOT_FOUND, "Order not found"));
        if (!order.isPaid()) {
            throw ApiException.conflict(
                    ErrorCodes.ORDER_NOT_PAID,
                    "Receipt is available only after confirmed payment.");
        }
        return initialize(order);
    }

    @Transactional(readOnly = true)
    public java.util.List<Order> getPaidOrders() {
        java.util.List<Order> orders =
                orderRepository.findByStatusOrderByPaidAtAscOrderNumberAsc(OrderStatus.PAID);
        orders.forEach(this::initialize);
        return orders;
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    /**
     * Enforce the contract's {@code Idempotency-Key} length bounds (8-128 chars).
     * The OpenAPI spec declares these bounds; the controller only binds the
     * header, so the service owns the actual validation.
     */
    private static void validateIdempotencyKey(String key) {
        if (key == null || key.length() < 8 || key.length() > 128) {
            throw ApiException.unprocessable(
                    ErrorCodes.INVALID_REQUEST,
                    "Idempotency-Key must be between 8 and 128 characters.");
        }
    }

    /** Canonical, order-independent form of the request for fingerprinting. */
    private static String canonical(CreateOrderRequest request) {
        String items = request.items().stream()
                .sorted(java.util.Comparator.comparing(i -> i.itemId()))
                .map(i -> i.itemId() + ":" + i.quantity())
                .collect(Collectors.joining(","));
        return request.customerName() + "|" + items;
    }
}
