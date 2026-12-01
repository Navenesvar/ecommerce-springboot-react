package com.project.ecommerce.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.project.ecommerce.dto.CartItemResponse;
import com.project.ecommerce.dto.CartRequest;
import com.project.ecommerce.dto.CartUpdateRequest;
import com.project.ecommerce.service.CartService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService service;

    public CartController(CartService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CartItemResponse addToCart(@Valid @RequestBody CartRequest request) {
        return service.addToCart(request);
    }

    @GetMapping
    public List<CartItemResponse> getCartItems() {
        return service.getCartItems();
    }

    @PutMapping("/{id}")
    public CartItemResponse updateQuantity(
            @PathVariable("id") Long id,
            @Valid @RequestBody CartUpdateRequest request) {

        return service.updateQuantity(id, request);
    }

    @DeleteMapping("/{id}")
    public String removeItem(@PathVariable("id") Long id) {
        service.removeItem(id);
        return "Item Removed";
    }
}
