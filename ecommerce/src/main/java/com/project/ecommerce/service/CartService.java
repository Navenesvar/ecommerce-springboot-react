package com.project.ecommerce.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

/** Every method works only on the logged-in user's own cart rows. */
@Service
public class CartService {

    private final CartRepository repository;
    private final ProductRepository productRepository;
    private final CurrentUser currentUser;

    public CartService(CartRepository repository,
                       ProductRepository productRepository,
                       CurrentUser currentUser) {
        this.repository = repository;
        this.productRepository = productRepository;
        this.currentUser = currentUser;
    }

    @Transactional
    public CartItemResponse addToCart(CartRequest request) {

        User user = currentUser.get();

        Product product = productRepository.findById(request.getProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

        // Adding the same product again increases the existing line instead of creating a duplicate.
        Cart cart = repository.findByUserIdAndProductId(user.getId(), product.getId())
                .orElseGet(() -> {
                    Cart created = new Cart();
                    created.setUserId(user.getId());
                    created.setProduct(product);
                    created.setQuantity(0);
                    return created;
                });

        int newQuantity = cart.getQuantity() + request.getQuantity();
        ensureStock(product, newQuantity);
        cart.setQuantity(newQuantity);

        return CartItemResponse.from(repository.save(cart));
    }

    @Transactional(readOnly = true)
    public List<CartItemResponse> getCartItems() {
        User user = currentUser.get();
        return repository.findByUserIdOrderByIdAsc(user.getId())
                .stream()
                .map(CartItemResponse::from)
                .toList();
    }

    /** Saves the new quantity (this is what the + / - buttons call). */
    @Transactional
    public CartItemResponse updateQuantity(Long id, CartUpdateRequest request) {

        User user = currentUser.get();

        Cart cart = repository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found"));

        ensureStock(cart.getProduct(), request.getQuantity());
        cart.setQuantity(request.getQuantity());

        return CartItemResponse.from(repository.save(cart));
    }

    @Transactional
    public void removeItem(Long id) {

        User user = currentUser.get();

        // Looking it up by (id AND user) means nobody can delete someone else's cart line.
        Cart cart = repository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found"));

        repository.delete(cart);
    }

    private static void ensureStock(Product product, int wanted) {
        int stock = product.getStock() == null ? 0 : product.getStock();
        if (wanted > stock) {
            throw new InsufficientStockException(product.getName(), stock);
        }
    }
}
