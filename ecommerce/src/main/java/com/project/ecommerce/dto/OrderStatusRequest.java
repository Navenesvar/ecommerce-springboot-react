package com.project.ecommerce.dto;

import com.project.ecommerce.entity.OrderStatus;

import jakarta.validation.constraints.NotNull;

public class OrderStatusRequest {

    @NotNull(message = "Status is required")
    private OrderStatus status;

    public OrderStatusRequest() {
    }

    public OrderStatusRequest(OrderStatus status) {
        this.status = status;
    }

    public OrderStatus getStatus() { return status; }
    public void setStatus(OrderStatus status) { this.status = status; }
}
