package com.project.ecommerce.dto;

import com.project.ecommerce.entity.Cart;
import com.project.ecommerce.entity.Product;

public record CartItemResponse(Long id, Integer quantity, Product product, double subtotal) {

    public static CartItemResponse from(Cart cart) {
        Product product = cart.getProduct();
        double price = product != null && product.getPrice() != null ? product.getPrice() : 0.0;
        return new CartItemResponse(
                cart.getId(),
                cart.getQuantity(),
                product,
                Math.round(price * cart.getQuantity() * 100.0) / 100.0);
    }
}
