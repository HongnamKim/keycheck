package com.keycheck.shopping.repository;

import com.keycheck.shopping.domain.Product;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {
  Optional<Product> findByProductKey(String productKey);
}
