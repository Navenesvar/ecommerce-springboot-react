package com.project.ecommerce.service;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.project.ecommerce.entity.Product;
import com.project.ecommerce.exception.ResourceNotFoundException;
import com.project.ecommerce.repository.CartRepository;
import com.project.ecommerce.repository.ProductRepository;

@Service
public class ProductService {

    public static final int MAX_PAGE_SIZE = 50;

    private final ProductRepository repository;
    private final CartRepository cartRepository;

    public ProductService(ProductRepository repository, CartRepository cartRepository) {
        this.repository = repository;
        this.cartRepository = cartRepository;
    }

    public Product save(Product product) {
        return repository.save(product);
    }

    /** One page of products, newest first, optionally filtered by a name search. */
    public Page<Product> search(String query, int page, int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "id"));

        if (query == null || query.isBlank()) {
            return repository.findAll(pageable);
        }
        return repository.findByNameContainingIgnoreCase(query.trim(), pageable);
    }

    public Optional<Product> getById(Long id) {
        return repository.findById(id);
    }

    public Product update(Long id, Product updated) {

        Product product = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

        product.setName(updated.getName());
        product.setDescription(updated.getDescription());
        product.setPrice(updated.getPrice());
        product.setImageUrl(updated.getImageUrl());
        product.setStock(updated.getStock());

        return repository.save(product);
    }

    @Transactional
    public void delete(Long id) {

        if (!repository.existsById(id)) {
            throw new ResourceNotFoundException("Product not found");
        }

        // Remove it from every cart first, otherwise the foreign key blocks the delete.
        // Past orders keep their own copy of the name and price, so history is unaffected.
        cartRepository.deleteByProductId(id);
        repository.deleteById(id);
    }
}
