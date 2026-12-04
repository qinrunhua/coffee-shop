package com.coffeeshop.repository;

import com.coffeeshop.domain.Order;
import com.coffeeshop.domain.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, Long> {

    Optional<Order> findById(UUID id);

    /**
     * Paid orders ascending by paidAt, then orderNumber as the stable tie-breaker.
     */
    @Query("select o from Order o where o.status = :status order by o.paidAt asc, o.orderNumber asc")
    List<Order> findByStatusOrderByPaidAtAscOrderNumberAsc(@Param("status") OrderStatus status);
}
