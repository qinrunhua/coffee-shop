package com.coffeeshop.service;

import com.coffeeshop.domain.ComboOffer;
import com.coffeeshop.domain.MenuItem;
import com.coffeeshop.exception.ApiException;
import com.coffeeshop.exception.ErrorCodes;
import com.coffeeshop.repository.ComboOfferRepository;
import com.coffeeshop.repository.MenuItemRepository;
import com.coffeeshop.web.dto.CreateOrderRequest;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Server-authoritative pricing. Snapshot logic: subtotal is the sum of
 * unitPrice * quantity; the 1+1 combo discount applies min(qA, qB) times and
 * each item unit can be discounted at most once. All values stay integer minor
 * units, never floating point.
 */
@Service
public class PricingService {

    private final MenuItemRepository menuItemRepository;
    private final ComboOfferRepository comboOfferRepository;

    public PricingService(MenuItemRepository menuItemRepository,
                          ComboOfferRepository comboOfferRepository) {
        this.menuItemRepository = menuItemRepository;
        this.comboOfferRepository = comboOfferRepository;
    }

    public PriceSnapshot price(CreateOrderRequest request) {
        Map<String, Integer> quantities = new HashMap<>();
        long subtotal = 0;

        for (CreateOrderRequest.OrderItemRequest item : request.items()) {
            MenuItem menuItem = menuItemRepository.findByItemId(item.itemId())
                    .orElseThrow(() -> ApiException.unprocessable(
                            ErrorCodes.ITEM_NOT_FOUND,
                            "Unknown item: " + item.itemId()));
            if (!menuItem.isAvailable()) {
                throw ApiException.unprocessable(
                        ErrorCodes.ITEM_NOT_FOUND,
                        "Item is not available: " + item.itemId());
            }
            int qty = item.quantity();
            quantities.merge(item.itemId(), qty, Integer::sum);
            subtotal += menuItem.getPriceMinor() * qty;
        }

        long discount = computeComboDiscount(quantities);
        long total = subtotal - discount;
        return new PriceSnapshot(subtotal, discount, total);
    }

    private long computeComboDiscount(Map<String, Integer> quantities) {
        long discount = 0;
        for (ComboOffer offer : comboOfferRepository.findByActiveTrue()) {
            int firstQty = quantities.getOrDefault(offer.getFirstItemId(), 0);
            int secondQty = quantities.getOrDefault(offer.getSecondItemId(), 0);
            int pairs = Math.min(firstQty, secondQty);
            if (pairs <= 0) {
                continue;
            }
            MenuItem first = menuItemRepository.findByItemId(offer.getFirstItemId()).orElse(null);
            MenuItem second = menuItemRepository.findByItemId(offer.getSecondItemId()).orElse(null);
            if (first == null || second == null) {
                continue;
            }
            long sumIndividual = first.getPriceMinor() + second.getPriceMinor();
            long savingPerPair = sumIndividual - offer.getBundlePriceMinor();
            if (savingPerPair > 0) {
                discount += savingPerPair * pairs;
                // Each item unit can be discounted at most once.
                quantities.put(offer.getFirstItemId(), firstQty - pairs);
                quantities.put(offer.getSecondItemId(), secondQty - pairs);
            }
        }
        return discount;
    }

    /** Immutable result of a pricing snapshot. */
    public record PriceSnapshot(long subtotalMinor, long discountMinor, long totalMinor) {
    }
}
