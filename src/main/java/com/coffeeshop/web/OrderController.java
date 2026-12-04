package com.coffeeshop.web;

import com.coffeeshop.domain.Category;
import com.coffeeshop.domain.ComboOffer;
import com.coffeeshop.domain.MenuItem;
import com.coffeeshop.domain.Order;
import com.coffeeshop.repository.CategoryRepository;
import com.coffeeshop.repository.ComboOfferRepository;
import com.coffeeshop.repository.MenuItemRepository;
import com.coffeeshop.service.OrderService;
import com.coffeeshop.web.dto.CreateOrderRequest;
import com.coffeeshop.web.dto.MenuResponse;
import com.coffeeshop.web.dto.MockPaymentRequest;
import com.coffeeshop.web.dto.OrderResponse;
import com.coffeeshop.web.dto.PaidOrdersResponse;
import com.coffeeshop.web.dto.PaymentResultResponse;
import com.coffeeshop.web.dto.ReceiptResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class OrderController {

    private final OrderService orderService;
    private final MenuItemRepository menuItemRepository;
    private final CategoryRepository categoryRepository;
    private final ComboOfferRepository comboOfferRepository;

    public OrderController(OrderService orderService,
                           MenuItemRepository menuItemRepository,
                           CategoryRepository categoryRepository,
                           ComboOfferRepository comboOfferRepository) {
        this.orderService = orderService;
        this.menuItemRepository = menuItemRepository;
        this.categoryRepository = categoryRepository;
        this.comboOfferRepository = comboOfferRepository;
    }

    @GetMapping("/menu")
    public MenuResponse getMenu() {
        List<Category> categories = categoryRepository.findAll();
        List<MenuItem> items = menuItemRepository.findByAvailableTrue();
        List<ComboOffer> offers = comboOfferRepository.findByActiveTrue();
        return new MenuResponse(
                "USD",
                categories.stream().map(MenuResponse.CategoryResponse::from).toList(),
                items.stream().map(MenuResponse.MenuItemResponse::from).toList(),
                offers.stream().map(MenuResponse.ComboOfferResponse::from).toList());
    }

    @PostMapping("/orders")
    public ResponseEntity<OrderResponse> createOrder(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreateOrderRequest request) {
        Order order = orderService.createOrder(request, idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED).body(OrderResponse.from(order));
    }

    @GetMapping("/orders/{orderId}")
    public OrderResponse getOrder(@PathVariable UUID orderId) {
        return OrderResponse.from(orderService.getOrder(orderId));
    }

    @PostMapping("/orders/{orderId}/payments/mock")
    public PaymentResultResponse simulatePayment(
            @PathVariable UUID orderId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody MockPaymentRequest request) {
        Order order = orderService.simulatePayment(orderId, request, idempotencyKey);
        String outcome = order.isPaid() ? "APPROVED" : "DECLINED";
        return PaymentResultResponse.of(outcome, order);
    }

    @GetMapping("/orders/{orderId}/receipt")
    public ReceiptResponse getReceipt(@PathVariable UUID orderId) {
        return ReceiptResponse.from(orderService.getReceipt(orderId));
    }

    @GetMapping("/owner/orders")
    public PaidOrdersResponse getPaidOrders() {
        return PaidOrdersResponse.from(orderService.getPaidOrders());
    }
}
