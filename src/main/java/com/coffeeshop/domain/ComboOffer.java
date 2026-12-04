package com.coffeeshop.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** A 1+1 bundle offer: a fixed price for one unit of item A plus one unit of item B. */
@Entity
@Table(name = "combo_offer", uniqueConstraints = @UniqueConstraint(name = "uk_combo_offer_id", columnNames = "id"))
public class ComboOffer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long pk;

    private String id;

    private String name;

    private String firstItemId;

    private String secondItemId;

    private long bundlePriceMinor;

    private boolean active;

    protected ComboOffer() {
    }

    public ComboOffer(String id, String name, String firstItemId, String secondItemId,
                      long bundlePriceMinor, boolean active) {
        this.id = id;
        this.name = name;
        this.firstItemId = firstItemId;
        this.secondItemId = secondItemId;
        this.bundlePriceMinor = bundlePriceMinor;
        this.active = active;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getFirstItemId() {
        return firstItemId;
    }

    public String getSecondItemId() {
        return secondItemId;
    }

    public long getBundlePriceMinor() {
        return bundlePriceMinor;
    }

    public boolean isActive() {
        return active;
    }
}
