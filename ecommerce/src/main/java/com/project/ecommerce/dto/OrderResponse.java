package com.project.ecommerce.dto;

import java.time.Instant;
import java.util.List;

import com.project.ecommerce.entity.Order;
import com.project.ecommerce.entity.OrderStatus;
import com.project.ecommerce.entity.PaymentMethod;
import com.project.ecommerce.entity.PaymentStatus;

public record OrderResponse(
        Long id,
        OrderStatus status,
        PaymentMethod paymentMethod,
        PaymentStatus paymentStatus,
        Double totalAmount,
        String shippingAddress,
        Instant createdAt,
        List<OrderItemResponse> items) {

    /** Must be called while the order's items can still be loaded (inside the service transaction). */
    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getStatus(),
                order.getPaymentMethod(),
                order.getPaymentStatus(),
                order.getTotalAmount() == null ? 0.0 : order.getTotalAmount(),
                order.getShippingAddress(),
                order.getCreatedAt(),
                order.getItems().stream().map(OrderItemResponse::from).toList());
    }
}
