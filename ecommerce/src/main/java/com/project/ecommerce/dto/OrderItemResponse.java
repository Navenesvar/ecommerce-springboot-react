package com.project.ecommerce.dto;

import com.project.ecommerce.entity.OrderItem;

public record OrderItemResponse(
        Long productId,
        String productName,
        Double unitPrice,
        Integer quantity,
        Double lineTotal) {

    public static OrderItemResponse from(OrderItem item) {
        return new OrderItemResponse(
                item.getProductId(),
                item.getProductName(),
                item.getUnitPrice(),
                item.getQuantity(),
                item.getLineTotal());
    }
}
