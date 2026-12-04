package com.coffeeshop.service;

import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Simple sequential order-number generator: {@code C-1001, C-1002, ...}.
 * A real multi-node deployment would use a DB sequence or snowflake id.
 */
@Component
public class OrderNumberGenerator {

    private final AtomicLong counter = new AtomicLong(1000);

    public String next() {
        return "C-" + counter.incrementAndGet();
    }
}
