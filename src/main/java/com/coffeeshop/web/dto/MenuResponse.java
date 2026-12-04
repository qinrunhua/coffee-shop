package com.coffeeshop.web.dto;

import com.coffeeshop.domain.Category;
import com.coffeeshop.domain.ComboOffer;
import com.coffeeshop.domain.MenuItem;

import java.util.List;

public record MenuResponse(
        String currency,
        List<CategoryResponse> categories,
        List<MenuItemResponse> items,
        List<ComboOfferResponse> comboOffers) {

    public record CategoryResponse(String id, String name) {
        public static CategoryResponse from(Category c) {
            return new CategoryResponse(c.getId(), c.getName());
        }
    }

    public record MenuItemResponse(
            String id,
            String categoryId,
            String name,
            long priceMinor,
            String currency,
            int availableStock,
            boolean available) {
        public static MenuItemResponse from(MenuItem m) {
            return new MenuItemResponse(
                    m.getItemId(), m.getCategoryId(), m.getName(),
                    m.getPriceMinor(), m.getCurrency(), m.getAvailableStock(), m.isAvailable());
        }
    }

    public record ComboOfferResponse(
            String id,
            String name,
            String firstItemId,
            String secondItemId,
            long bundlePriceMinor,
            boolean active) {
        public static ComboOfferResponse from(ComboOffer o) {
            return new ComboOfferResponse(
                    o.getId(), o.getName(), o.getFirstItemId(),
                    o.getSecondItemId(), o.getBundlePriceMinor(), o.isActive());
        }
    }
}
