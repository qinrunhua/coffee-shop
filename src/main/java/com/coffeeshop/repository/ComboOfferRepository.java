package com.coffeeshop.repository;

import com.coffeeshop.domain.ComboOffer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ComboOfferRepository extends JpaRepository<ComboOffer, Long> {

    List<ComboOffer> findByActiveTrue();
}
