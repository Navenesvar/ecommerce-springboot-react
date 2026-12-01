package com.project.ecommerce.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.project.ecommerce.dto.PageResponse;
import com.project.ecommerce.dto.ProductRequest;
import com.project.ecommerce.entity.Product;
import com.project.ecommerce.exception.ResourceNotFoundException;
import com.project.ecommerce.service.ProductService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService service;

    public ProductController(ProductService service) {
        this.service = service;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Product createProduct(@Valid @RequestBody ProductRequest request) {
        return service.save(toEntity(request));
    }

    /** GET /api/products?q=phone&page=0&size=12 */
    @GetMapping
    public PageResponse<Product> getProducts(
            @RequestParam(name = "q", required = false) String query,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "12") int size) {

        return PageResponse.from(service.search(query, page, size));
    }

    @GetMapping("/{id}")
    public Product getProduct(@PathVariable("id") Long id) {
        return service.getById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    public Product updateProduct(
            @PathVariable("id") Long id,
            @Valid @RequestBody ProductRequest request) {

        return service.update(id, toEntity(request));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public String deleteProduct(@PathVariable("id") Long id) {
        service.delete(id);
        return "Product Deleted";
    }

    private static Product toEntity(ProductRequest request) {
        Product product = new Product();
        product.setName(request.getName().trim());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
        product.setImageUrl(request.getImageUrl());
        product.setStock(request.getStock());
        return product;
    }
}
