package com.coffeeshop.repository;

import com.coffeeshop.domain.MenuItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MenuItemRepository extends JpaRepository<MenuItem, Long> {

    Optional<MenuItem> findByItemId(String itemId);

    List<MenuItem> findByAvailableTrue();

    /**
     * Atomic, race-safe inventory decrement: only succeeds while there is
     * enough stock, so concurrent purchasers cannot drive stock negative.
     * Returns the number of rows affected (1 = success, 0 = not enough stock).
     */
    @Modifying
    @Query("update MenuItem m set m.availableStock = m.availableStock - :quantity "
            + "where m.itemId = :itemId and m.availableStock >= :quantity")
    int decrementStock(@Param("itemId") String itemId, @Param("quantity") int quantity);
}
