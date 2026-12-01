package com.project.ecommerce.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.project.ecommerce.dto.OrderRequest;
import com.project.ecommerce.dto.OrderResponse;
import com.project.ecommerce.dto.OrderStatusRequest;
import com.project.ecommerce.dto.PageResponse;
import com.project.ecommerce.service.OrderService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @PostMapping("/place")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse placeOrder(@Valid @RequestBody OrderRequest request) {
        return service.placeOrder(request);
    }

    /** GET /api/orders/my-orders?page=0&size=10 (newest first) */
    @GetMapping("/my-orders")
    public PageResponse<OrderResponse> getMyOrders(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {

        return service.getMyOrders(page, size);
    }

    @GetMapping("/{id}")
    public OrderResponse getMyOrder(@PathVariable("id") Long id) {
        return service.getMyOrder(id);
    }

    @PostMapping("/{id}/cancel")
    public OrderResponse cancelMyOrder(@PathVariable("id") Long id) {
        return service.cancelMyOrder(id);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}/status")
    public OrderResponse updateStatus(
            @PathVariable("id") Long id,
            @Valid @RequestBody OrderStatusRequest request) {

        return service.updateStatus(id, request.getStatus());
    }
}
