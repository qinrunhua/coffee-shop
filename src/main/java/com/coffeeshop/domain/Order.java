package com.coffeeshop.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * An order with a server-authoritative price snapshot taken at creation time.
 * Prices never change afterwards, even if the catalogue changes.
 */
@Entity
@Table(name = "orders",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_order_id", columnNames = "id"),
                @UniqueConstraint(name = "uk_order_number", columnNames = "orderNumber")
        })
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long pk;

    @Column(nullable = false)
    private UUID id = UUID.randomUUID();

    @Column(nullable = false)
    private String orderNumber;

    @Column(nullable = false)
    private String customerName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    @Column(nullable = false, length = 3)
    private String currency;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderLine> lines = new ArrayList<>();

    @Column(nullable = false)
    private long subtotalMinor;

    @Column(nullable = false)
    private long discountMinor;

    @Column(nullable = false)
    private long totalMinor;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant paidAt;

    protected Order() {
    }

    public Order(String orderNumber, String customerName, String currency,
                 long subtotalMinor, long discountMinor, long totalMinor) {
        this.orderNumber = orderNumber;
        this.customerName = customerName;
        this.status = OrderStatus.PENDING_PAYMENT;
        this.currency = currency;
        this.subtotalMinor = subtotalMinor;
        this.discountMinor = discountMinor;
        this.totalMinor = totalMinor;
        this.createdAt = Instant.now();
    }

    public void addLine(OrderLine line) {
        line.setOrder(this);
        this.lines.add(line);
    }

    public void markPaid(Instant paidAt) {
        this.status = OrderStatus.PAID;
        this.paidAt = paidAt;
    }

    public Long getPk() {
        return pk;
    }

    public UUID getId() {
        return id;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public String getCustomerName() {
        return customerName;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public String getCurrency() {
        return currency;
    }

    public List<OrderLine> getLines() {
        return lines;
    }

    public long getSubtotalMinor() {
        return subtotalMinor;
    }

    public long getDiscountMinor() {
        return discountMinor;
    }

    public long getTotalMinor() {
        return totalMinor;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getPaidAt() {
        return paidAt;
    }

    public boolean isPaid() {
        return status == OrderStatus.PAID;
    }
}
