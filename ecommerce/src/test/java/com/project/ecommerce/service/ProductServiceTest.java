package com.project.ecommerce.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.project.ecommerce.entity.Product;
import com.project.ecommerce.exception.ResourceNotFoundException;
import com.project.ecommerce.repository.CartRepository;
import com.project.ecommerce.repository.ProductRepository;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository repository;

    @Mock
    private CartRepository cartRepository;

    private ProductService service;

    private Product product;

    @BeforeEach
    void setUp() {
        service = new ProductService(repository, cartRepository);

        product = new Product();
        product.setId(1L);
        product.setName("Laptop");
        product.setDescription("Gaming Laptop");
        product.setPrice(75000.0);
        product.setImageUrl("image.jpg");
        product.setStock(3);
    }

    @Test
    void saveProduct() {
        when(repository.save(product)).thenReturn(product);

        Product saved = service.save(product);

        assertNotNull(saved);
        assertEquals("Laptop", saved.getName());
    }

    @Test
    void searchWithoutQueryReturnsEverythingPaged() {
        Page<Product> page = new PageImpl<>(List.of(product));
        when(repository.findAll(any(Pageable.class))).thenReturn(page);

        Page<Product> result = service.search("  ", 0, 12);

        assertEquals(1, result.getTotalElements());
        verify(repository, never()).findByNameContainingIgnoreCase(any(String.class), any(Pageable.class));
    }

    @Test
    void searchWithQueryFiltersByName() {
        Page<Product> page = new PageImpl<>(List.of(product));
        when(repository.findByNameContainingIgnoreCase(eq("lap"), any(Pageable.class))).thenReturn(page);

        Page<Product> result = service.search(" lap ", 0, 12);

        assertEquals(1, result.getContent().size());
    }

    @Test
    void searchClampsPageSizeAndNegativePage() {
        when(repository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        service.search(null, -5, 100000);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(captor.capture());
        assertEquals(0, captor.getValue().getPageNumber());
        assertEquals(ProductService.MAX_PAGE_SIZE, captor.getValue().getPageSize());
    }

    @Test
    void getProductById() {
        when(repository.findById(1L)).thenReturn(Optional.of(product));

        Optional<Product> result = service.getById(1L);

        assertTrue(result.isPresent());
        assertEquals("Laptop", result.get().getName());
    }

    @Test
    void updateProductChangesAllFieldsIncludingStock() {
        Product updated = new Product();
        updated.setName("MacBook");
        updated.setDescription("Apple Laptop");
        updated.setPrice(120000.0);
        updated.setImageUrl("mac.jpg");
        updated.setStock(9);

        when(repository.findById(1L)).thenReturn(Optional.of(product));
        when(repository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        Product result = service.update(1L, updated);

        assertEquals("MacBook", result.getName());
        assertEquals(120000.0, result.getPrice());
        assertEquals(9, result.getStock());
    }

    @Test
    void updateMissingProductIsNotFound() {
        when(repository.findById(42L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.update(42L, new Product()));
    }

    @Test
    void deleteRemovesTheProductFromCartsFirst() {
        when(repository.existsById(1L)).thenReturn(true);

        service.delete(1L);

        InOrder order = inOrder(cartRepository, repository);
        order.verify(cartRepository).deleteByProductId(1L);
        order.verify(repository).deleteById(1L);
    }

    @Test
    void deleteMissingProductIsNotFound() {
        when(repository.existsById(42L)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () -> service.delete(42L));

        verify(repository, never()).deleteById(any(Long.class));
    }
}
