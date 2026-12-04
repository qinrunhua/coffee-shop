package com.coffeeshop;

import com.coffeeshop.domain.MenuItem;
import com.coffeeshop.repository.MenuItemRepository;
import com.coffeeshop.service.OrderService;
import com.coffeeshop.web.dto.CreateOrderRequest;
import com.coffeeshop.web.dto.MockPaymentRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Direct proof of the last-item race invariant: when N concurrent purchasers
 * each try to buy the last unit of a stock-1 item, exactly one succeeds and
 * inventory never goes negative. Uses a real thread pool to exercise the
 * conditional-update path under true concurrency.
 */
@SpringBootTest
class ConcurrencyRaceTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private MenuItemRepository menuItemRepository;

    @Test
    void lastItemRace_exactlyOneWinner_andNoNegativeStock() throws Exception {
        // A dedicated item with exactly 1 unit in stock.
        menuItemRepository.save(new MenuItem("race-item", "beverages", "Race Item", 500, "USD", 1, true));

        int contenders = 8;
        ExecutorService pool = Executors.newFixedThreadPool(contenders);
        CountDownLatch ready = new CountDownLatch(contenders);
        CountDownLatch start = new CountDownLatch(1);

        List<Future<String>> futures = new ArrayList<>();
        for (int i = 0; i < contenders; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await(); // release all threads at the same moment
                String key = "race-key-" + idx;
                OrderService orderServiceLocal = orderService;
                try {
                    // 1) create order (each contender orders the single unit)
                    var order = orderServiceLocal.createOrder(
                            new CreateOrderRequest("Buyer-" + idx,
                                    List.of(new CreateOrderRequest.OrderItemRequest("race-item", 1))),
                            key);
                    // 2) attempt payment
                    orderServiceLocal.simulatePayment(
                            order.getId(),
                            new MockPaymentRequest(MockPaymentRequest.Outcome.APPROVE),
                            key + "-pay");
                    return "WON";
                } catch (Exception e) {
                    // Insufficient stock (or any conflict) means this contender lost the race.
                    return "LOST";
                }
            }));
        }

        assertTrue(ready.await(10, TimeUnit.SECONDS), "contenders did not reach the gate");
        start.countDown();

        int won = 0;
        int lost = 0;
        for (Future<String> f : futures) {
            String outcome = f.get(30, TimeUnit.SECONDS);
            if ("WON".equals(outcome)) {
                won++;
            } else {
                lost++;
            }
        }
        pool.shutdown();

        MenuItem after = menuItemRepository.findByItemId("race-item").orElseThrow();
        assertEquals(1, won, "exactly one purchaser must win the last unit");
        assertEquals(contenders - 1, lost, "all other purchasers must lose");
        assertEquals(0, after.getAvailableStock(), "stock must reach exactly zero");
        assertTrue(after.getAvailableStock() >= 0, "stock must never go negative");
    }
}
