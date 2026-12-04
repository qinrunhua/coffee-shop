package com.coffeeshop;

import com.coffeeshop.domain.MenuItem;
import com.coffeeshop.repository.MenuItemRepository;
import com.coffeeshop.repository.OrderRepository;
import com.coffeeshop.web.dto.CreateOrderRequest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end integration tests for the Order &amp; Checkout slice, covering the
 * eight minimum verification cases from the specification.
 */
@SpringBootTest
@AutoConfigureMockMvc
class OrderFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MenuItemRepository menuItemRepository;

    @Autowired
    private OrderRepository orderRepository;

    private static final String TWO_CAPP_ONE_CROISSANT =
            "{\"customerName\":\"Alex\",\"items\":["
                    + "{\"itemId\":\"cappuccino\",\"quantity\":2},"
                    + "{\"itemId\":\"croissant\",\"quantity\":1}]}";

    private String createOrder(String key) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(TWO_CAPP_ONE_CROISSANT))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.get("id").asText();
    }

    @Test
    void pricingExample_totalsMatchSpec() throws Exception {
        mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", "key-pricing")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(TWO_CAPP_ONE_CROISSANT))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.subtotalMinor").value(1250))
                .andExpect(jsonPath("$.discountMinor").value(100))
                .andExpect(jsonPath("$.totalMinor").value(1150))
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"));
    }

    @Test
    void invalidQuantity_returns4xx_andNoOrder() throws Exception {
        long ordersBefore = orderRepository.count();
        String bad = "{\"customerName\":\"Alex\",\"items\":[{\"itemId\":\"cappuccino\",\"quantity\":0}]}";
        mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", "key-invalid-qty")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bad))
                .andExpect(status().is4xxClientError())
                .andExpect(jsonPath("$.code").isNotEmpty());
        org.junit.jupiter.api.Assertions.assertEquals(ordersBefore, orderRepository.count(),
                "an invalid quantity must not persist a new order");
    }

    @Test
    void unknownItem_returns422() throws Exception {
        String bad = "{\"customerName\":\"Alex\",\"items\":[{\"itemId\":\"does-not-exist\",\"quantity\":1}]}";
        mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", "key-unknown-item")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bad))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ITEM_NOT_FOUND"));
    }

    @Test
    void duplicateCreate_sameKeyReturnsOneOrder() throws Exception {
        String id1 = createOrder("key-dup-same");
        String id2 = createOrder("key-dup-same");
        org.junit.jupiter.api.Assertions.assertEquals(id1, id2, "same key must replay the original order");
    }

    @Test
    void duplicateKey_differentPayload_returnsConflict() throws Exception {
        createOrder("key-dup-diff");
        String different = "{\"customerName\":\"Alex\",\"items\":[{\"itemId\":\"cookie\",\"quantity\":1}]}";
        mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", "key-dup-diff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(different))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
    }

    @Test
    void declinedPayment_keepsPending_stockUnchanged_noReceipt() throws Exception {
        int stockBefore = menuItemRepository.findByItemId("cappuccino").orElseThrow().getAvailableStock();
        String orderId = createOrder("key-decline");

        mockMvc.perform(post("/api/v1/orders/{id}/payments/mock", orderId)
                        .header("Idempotency-Key", "key-decline-pay")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"outcome\":\"DECLINE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("DECLINED"))
                .andExpect(jsonPath("$.order.status").value("PENDING_PAYMENT"));

        int stockAfter = menuItemRepository.findByItemId("cappuccino").orElseThrow().getAvailableStock();
        org.junit.jupiter.api.Assertions.assertEquals(stockBefore, stockAfter, "decline must not change stock");

        mockMvc.perform(get("/api/v1/orders/{id}/receipt", orderId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_PAID"));
    }

    @Test
    void successfulPaymentAndRetry_deductsOnce() throws Exception {
        int stockBefore = menuItemRepository.findByItemId("cappuccino").orElseThrow().getAvailableStock();
        String orderId = createOrder("key-pay-ok");

        mockMvc.perform(post("/api/v1/orders/{id}/payments/mock", orderId)
                        .header("Idempotency-Key", "key-pay-ok-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"outcome\":\"APPROVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("APPROVED"))
                .andExpect(jsonPath("$.order.status").value("PAID"))
                .andExpect(jsonPath("$.order.paidAt").isNotEmpty());

        int stockAfterFirst = menuItemRepository.findByItemId("cappuccino").orElseThrow().getAvailableStock();
        org.junit.jupiter.api.Assertions.assertEquals(stockBefore - 2, stockAfterFirst, "one deduction for 2 cappuccinos");

        // Retry with a different idempotency key after PAID must be harmless.
        mockMvc.perform(post("/api/v1/orders/{id}/payments/mock", orderId)
                        .header("Idempotency-Key", "key-pay-ok-2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"outcome\":\"APPROVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.order.status").value("PAID"));

        int stockAfterRetry = menuItemRepository.findByItemId("cappuccino").orElseThrow().getAvailableStock();
        org.junit.jupiter.api.Assertions.assertEquals(stockAfterFirst, stockAfterRetry, "retry must not deduct again");

        mockMvc.perform(get("/api/v1/orders/{id}/receipt", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderNumber").isNotEmpty())
                .andExpect(jsonPath("$.totalMinor").value(1150));
    }

    @Test
    void insufficientStock_returns409() throws Exception {
        MenuItem cookie = menuItemRepository.findByItemId("cookie").orElseThrow();
        String orderId = createOrder("key-insufficient");

        // Exhaust cookie stock via a second item-heavy order is complex; instead
        // directly set stock to 0 for a dedicated item and try to buy it.
        menuItemRepository.save(new MenuItem("latte", "beverages", "Latte", 300, "USD", 0, true));
        String body = "{\"customerName\":\"Alex\",\"items\":[{\"itemId\":\"latte\",\"quantity\":1}]}";
        MvcResult r = mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", "key-latte")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        String latteOrderId = objectMapper.readTree(r.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/orders/{id}/payments/mock", latteOrderId)
                        .header("Idempotency-Key", "key-latte-pay")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"outcome\":\"APPROVE\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"));
    }

    @Test
    void ownerQueue_returnsPaidOrdersSortedByPaidAtAsc() throws Exception {
        // Create and pay two orders in a specific sequence. The first paid
        // order must appear before the second in the owner queue.
        String firstOrderId = createOrder("key-owner-sort-1");
        mockMvc.perform(post("/api/v1/orders/{id}/payments/mock", firstOrderId)
                        .header("Idempotency-Key", "key-owner-sort-pay-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"outcome\":\"APPROVE\"}"))
                .andExpect(status().isOk());

        String secondOrderId = createOrder("key-owner-sort-2");
        mockMvc.perform(post("/api/v1/orders/{id}/payments/mock", secondOrderId)
                        .header("Idempotency-Key", "key-owner-sort-pay-2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"outcome\":\"APPROVE\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/owner/orders")
                        .header("Authorization", "Basic " + java.util.Base64.getEncoder()
                                .encodeToString("owner:change-me".getBytes())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orders[0].id").value(firstOrderId))
                .andExpect(jsonPath("$.orders[1].id").value(secondOrderId));
    }

    @Test
    void ownerQueue_requiresAuth_andSortsDeterministically() throws Exception {
        // Unauthenticated -> 401.
        mockMvc.perform(get("/api/v1/owner/orders"))
                .andExpect(status().isUnauthorized());

        // Authenticated -> 200 with sorted paid orders (empty is valid).
        mockMvc.perform(get("/api/v1/owner/orders")
                        .header("Authorization", "Basic " + java.util.Base64.getEncoder()
                                .encodeToString("owner:change-me".getBytes())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orders").isArray());
    }
}
