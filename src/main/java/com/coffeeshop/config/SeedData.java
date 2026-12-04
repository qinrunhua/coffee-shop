package com.coffeeshop.config;

import com.coffeeshop.domain.Category;
import com.coffeeshop.domain.ComboOffer;
import com.coffeeshop.domain.MenuItem;
import com.coffeeshop.repository.CategoryRepository;
import com.coffeeshop.repository.ComboOfferRepository;
import com.coffeeshop.repository.MenuItemRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Seed data matching the shared specification: USD currency, three products
 * with their stock, and a Cappuccino + Croissant 1+1 bundle at 700 minor units.
 */
@Configuration
public class SeedData {

    @Bean
    public CommandLineRunner seed(MenuItemRepository menuItems,
                                  CategoryRepository categories,
                                  ComboOfferRepository offers) {
        return args -> {
            if (categories.count() > 0) {
                return; // already seeded
            }
            categories.save(new Category("beverages", "Beverages"));
            categories.save(new Category("bakery", "Bakery"));

            menuItems.save(new MenuItem("cappuccino", "beverages", "Cappuccino", 450, "USD", 10, true));
            menuItems.save(new MenuItem("croissant", "bakery", "Croissant", 350, "USD", 8, true));
            menuItems.save(new MenuItem("cookie", "bakery", "Cookie", 250, "USD", 12, true));

            offers.save(new ComboOffer("coffee-pastry", "Coffee and pastry",
                    "cappuccino", "croissant", 700, true));
        };
    }
}
