package com.keycheck.shopping.repository;

import com.keycheck.shopping.domain.Listing;
import com.keycheck.shopping.domain.Offer;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OfferRepository extends JpaRepository<Offer, Long> {
  Optional<Offer> findByListingAndOptionName(Listing listing, String optionName);
}
