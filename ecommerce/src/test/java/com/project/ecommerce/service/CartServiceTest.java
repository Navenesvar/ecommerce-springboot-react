package com.project.ecommerce.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.project.ecommerce.dto.CartItemResponse;
import com.project.ecommerce.dto.CartRequest;
import com.project.ecommerce.dto.CartUpdateRequest;
import com.project.ecommerce.entity.Cart;
import com.project.ecommerce.entity.Product;
import com.project.ecommerce.entity.User;
import com.project.ecommerce.exception.InsufficientStockException;
import com.project.ecommerce.exception.ResourceNotFoundException;
import com.project.ecommerce.repository.CartRepository;
import com.project.ecommerce.repository.ProductRepository;
import com.project.ecommerce.security.CurrentUser;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    @Mock
    private CartRepository repository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CurrentUser currentUser;

    private CartService service;

    private User user;
    private Product product;
    private Cart cart;

    @BeforeEach
    void setUp() {
        service = new CartService(repository, productRepository, currentUser);

        user = new User();
        user.setId(10L);
        user.setEmail("test@gmail.com");

        product = new Product();
        product.setId(1L);
        product.setName("Laptop");
        product.setPrice(100.0);
        product.setStock(5);

        cart = new Cart();
        cart.setId(7L);
        cart.setUserId(10L);
        cart.setQuantity(2);
        cart.setProduct(product);
    }

    @Test
    void addToCartCreatesALineOwnedByTheCurrentUser() {
        when(currentUser.get()).thenReturn(user);
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(repository.findByUserIdAndProductId(10L, 1L)).thenReturn(Optional.empty());
        when(repository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));

        CartItemResponse result = service.addToCart(new CartRequest(1L, 2));

        ArgumentCaptor<Cart> saved = ArgumentCaptor.forClass(Cart.class);
        verify(repository).save(saved.capture());
        assertEquals(10L, saved.getValue().getUserId());
        assertEquals(2, result.quantity());
        assertEquals(200.0, result.subtotal());
    }

    @Test
    void addingTheSameProductAgainIncreasesTheExistingLine() {
        when(currentUser.get()).thenReturn(user);
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(repository.findByUserIdAndProductId(10L, 1L)).thenReturn(Optional.of(cart));
        when(repository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));

        CartItemResponse result = service.addToCart(new CartRequest(1L, 1));

        assertEquals(3, result.quantity());
    }

    @Test
    void addToCartRefusesMoreThanTheStock() {
        when(currentUser.get()).thenReturn(user);
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));
        when(repository.findByUserIdAndProductId(10L, 1L)).thenReturn(Optional.of(cart));

        // 2 already in the cart + 4 more = 6, but only 5 in stock
        assertThrows(InsufficientStockException.class, () -> service.addToCart(new CartRequest(1L, 4)));

        verify(repository, never()).save(any(Cart.class));
    }

    @Test
    void addToCartFailsForUnknownProduct() {
        when(currentUser.get()).thenReturn(user);
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.addToCart(new CartRequest(99L, 1)));
    }

    @Test
    void getCartItemsReturnsOnlyTheCurrentUsersLines() {
        when(currentUser.get()).thenReturn(user);
        when(repository.findByUserIdOrderByIdAsc(10L)).thenReturn(List.of(cart));

        List<CartItemResponse> items = service.getCartItems();

        assertEquals(1, items.size());
        verify(repository, never()).findAll();
    }

    @Test
    void updateQuantityIsSaved() {
        when(currentUser.get()).thenReturn(user);
        when(repository.findByIdAndUserId(7L, 10L)).thenReturn(Optional.of(cart));
        when(repository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));

        CartItemResponse result = service.updateQuantity(7L, new CartUpdateRequest(4));

        assertEquals(4, result.quantity());
        verify(repository).save(cart);
    }

    @Test
    void updateQuantityRefusesMoreThanTheStock() {
        when(currentUser.get()).thenReturn(user);
        when(repository.findByIdAndUserId(7L, 10L)).thenReturn(Optional.of(cart));

        assertThrows(InsufficientStockException.class,
                () -> service.updateQuantity(7L, new CartUpdateRequest(6)));

        verify(repository, never()).save(any(Cart.class));
    }

    @Test
    void updateQuantityOfSomeoneElsesLineIsNotFound() {
        when(currentUser.get()).thenReturn(user);
        when(repository.findByIdAndUserId(8L, 10L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.updateQuantity(8L, new CartUpdateRequest(2)));
    }

    @Test
    void removeItemDeletesOwnLine() {
        when(currentUser.get()).thenReturn(user);
        when(repository.findByIdAndUserId(7L, 10L)).thenReturn(Optional.of(cart));

        service.removeItem(7L);

        verify(repository).delete(cart);
    }

    @Test
    void removeItemOfSomeoneElsesLineIsNotFoundAndDeletesNothing() {
        when(currentUser.get()).thenReturn(user);
        when(repository.findByIdAndUserId(8L, 10L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.removeItem(8L));

        verify(repository, never()).delete(any(Cart.class));
        verify(repository, never()).deleteById(any(Long.class));
    }
}
