package com.project.ecommerce.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.project.ecommerce.entity.Cart;

public interface CartRepository extends JpaRepository<Cart, Long> {

    List<Cart> findByUserIdOrderByIdAsc(Long userId);

    Optional<Cart> findByIdAndUserId(Long id, Long userId);

    Optional<Cart> findByUserIdAndProductId(Long userId, Long productId);

    void deleteByProductId(Long productId);
}
