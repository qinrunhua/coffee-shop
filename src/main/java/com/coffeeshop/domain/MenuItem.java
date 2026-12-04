package com.coffeeshop.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Sellable menu item. Inventory is a simple integer count of sellable units
 * (no bill of materials), per the shared specification.
 */
@Entity
@Table(name = "menu_item", uniqueConstraints = @UniqueConstraint(name = "uk_menu_item_id", columnNames = "itemId"))
public class MenuItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long pk;

    @Column(nullable = false)
    private String itemId;

    @Column(nullable = false)
    private String categoryId;

    @Column(nullable = false)
    private String name;

    /** Price in integer minor units (cents). Floating-point money is prohibited. */
    @Column(nullable = false)
    private long priceMinor;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false)
    private int availableStock;

    @Column(nullable = false)
    private boolean available;

    protected MenuItem() {
    }

    public MenuItem(String itemId, String categoryId, String name, long priceMinor,
                    String currency, int availableStock, boolean available) {
        this.itemId = itemId;
        this.categoryId = categoryId;
        this.name = name;
        this.priceMinor = priceMinor;
        this.currency = currency;
        this.availableStock = availableStock;
        this.available = available;
    }

    public Long getPk() {
        return pk;
    }

    public String getItemId() {
        return itemId;
    }

    public String getCategoryId() {
        return categoryId;
    }

    public String getName() {
        return name;
    }

    public long getPriceMinor() {
        return priceMinor;
    }

    public String getCurrency() {
        return currency;
    }

    public int getAvailableStock() {
        return availableStock;
    }

    public boolean isAvailable() {
        return available;
    }

    public void decrementStock(int quantity) {
        this.availableStock -= quantity;
    }
}
