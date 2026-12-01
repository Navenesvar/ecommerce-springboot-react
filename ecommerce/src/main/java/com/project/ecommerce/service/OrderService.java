package com.project.ecommerce.service;

import java.util.Comparator;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.project.ecommerce.dto.OrderRequest;
import com.project.ecommerce.dto.OrderResponse;
import com.project.ecommerce.dto.PageResponse;
import com.project.ecommerce.entity.Cart;
import com.project.ecommerce.entity.Order;
import com.project.ecommerce.entity.OrderItem;
import com.project.ecommerce.entity.OrderStatus;
import com.project.ecommerce.entity.PaymentStatus;
import com.project.ecommerce.entity.Product;
import com.project.ecommerce.entity.User;
import com.project.ecommerce.exception.BadRequestException;
import com.project.ecommerce.exception.ConflictException;
import com.project.ecommerce.exception.InsufficientStockException;
import com.project.ecommerce.exception.PaymentFailedException;
import com.project.ecommerce.exception.ResourceNotFoundException;
import com.project.ecommerce.repository.CartRepository;
import com.project.ecommerce.repository.OrderRepository;
import com.project.ecommerce.repository.ProductRepository;
import com.project.ecommerce.security.CurrentUser;

@Service
public class OrderService {

    public static final int MAX_PAGE_SIZE = 50;

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final PaymentService paymentService;
    private final CurrentUser currentUser;

    public OrderService(
            OrderRepository orderRepository,
            CartRepository cartRepository,
            ProductRepository productRepository,
            PaymentService paymentService,
            CurrentUser currentUser) {

        this.orderRepository = orderRepository;
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
        this.paymentService = paymentService;
        this.currentUser = currentUser;
    }

    /**
     * Turns the logged-in user's cart (and only theirs) into an order. Everything below runs in a
     * single transaction: if stock runs out or payment fails, nothing is saved and the cart is kept.
     */
    @Transactional
    public OrderResponse placeOrder(OrderRequest request) {

        User user = currentUser.get();

        List<Cart> cartItems = cartRepository.findByUserIdOrderByIdAsc(user.getId());

        if (cartItems.isEmpty()) {
            throw new BadRequestException("Your cart is empty");
        }

        Order order = new Order();
        order.setUserId(user.getId());
        order.setShippingAddress(request.getShippingAddress().trim());
        order.setPaymentMethod(request.getPaymentMethod());

        double total = 0;

        // Always lock products in the same (id) order so two checkouts cannot deadlock.
        List<Cart> ordered = cartItems.stream()
                .sorted(Comparator.comparing(c -> c.getProduct() == null ? Long.MAX_VALUE : c.getProduct().getId()))
                .toList();

        for (Cart cart : ordered) {

            Product product = cart.getProduct();

            if (product == null || product.getPrice() == null) {
                throw new BadRequestException("An item in your cart is no longer available. Please remove it.");
            }

            int quantity = cart.getQuantity();

            // Atomic "decrease only if enough stock" - fails safely under concurrent checkouts.
            if (productRepository.decreaseStock(product.getId(), quantity) == 0) {
                int available = product.getStock() == null ? 0 : product.getStock();
                throw new InsufficientStockException(product.getName(), available);
            }

            OrderItem item = new OrderItem();
            item.setProductId(product.getId());
            item.setProductName(product.getName());
            item.setUnitPrice(product.getPrice());
            item.setQuantity(quantity);
            order.addItem(item);

            total += product.getPrice() * quantity;
        }

        total = round2(total);
        order.setTotalAmount(total);

        PaymentResult payment = paymentService.charge(user.getId(), total, request.getPaymentMethod());

        if (!payment.success()) {
            // Throwing rolls back the stock changes made above.
            throw new PaymentFailedException(
                    payment.message() == null ? "Payment failed" : payment.message());
        }

        order.setPaymentStatus(payment.status());
        order.setPaymentReference(payment.reference());
        order.setStatus(payment.status() == PaymentStatus.PAID ? OrderStatus.PAID : OrderStatus.PLACED);

        Order saved = orderRepository.save(order);

        // Empty only this user's cart.
        cartRepository.deleteAll(cartItems);

        return OrderResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> getMyOrders(int page, int size) {

        User user = currentUser.get();

        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "id"));

        Page<Order> orders = orderRepository.findByUserId(user.getId(), pageable);

        return PageResponse.from(orders.map(OrderResponse::from));
    }

    @Transactional(readOnly = true)
    public OrderResponse getMyOrder(Long id) {

        User user = currentUser.get();

        Order order = orderRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));

        return OrderResponse.from(order);
    }

    /** Customers can cancel their own order until it has shipped. Stock goes back on the shelf. */
    @Transactional
    public OrderResponse cancelMyOrder(Long id) {

        User user = currentUser.get();

        Order order = orderRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));

        cancel(order);

        return OrderResponse.from(orderRepository.save(order));
    }

    /** Admin: move an order forward (PAID -> SHIPPED -> DELIVERED) or cancel it. */
    @Transactional
    public OrderResponse updateStatus(Long id, OrderStatus newStatus) {

        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));

        if (newStatus == OrderStatus.CANCELLED) {
            cancel(order);
        } else {
            OrderStatus current = effectiveStatus(order);

            if (current == OrderStatus.CANCELLED || current == OrderStatus.DELIVERED
                    || newStatus.ordinal() <= current.ordinal()) {
                throw new ConflictException(
                        "Cannot change order status from " + current + " to " + newStatus);
            }

            order.setStatus(newStatus);

            // Cash on delivery is collected when the parcel is delivered (or marked paid).
            if ((newStatus == OrderStatus.DELIVERED || newStatus == OrderStatus.PAID)
                    && order.getPaymentStatus() == PaymentStatus.PENDING) {
                order.setPaymentStatus(PaymentStatus.PAID);
            }
        }

        return OrderResponse.from(orderRepository.save(order));
    }

    private void cancel(Order order) {

        OrderStatus current = effectiveStatus(order);

        if (current != OrderStatus.PLACED && current != OrderStatus.PAID) {
            throw new ConflictException("This order can no longer be cancelled (status: " + current + ")");
        }

        for (OrderItem item : order.getItems()) {
            productRepository.increaseStock(item.getProductId(), item.getQuantity());
        }

        if (order.getPaymentStatus() == PaymentStatus.PAID) {
            paymentService.refund(order.getPaymentReference(), order.getTotalAmount());
            order.setPaymentStatus(PaymentStatus.REFUNDED);
        }

        order.setStatus(OrderStatus.CANCELLED);
    }

    /** Orders created before statuses existed have no status; treat them as freshly placed. */
    private static OrderStatus effectiveStatus(Order order) {
        return order.getStatus() == null ? OrderStatus.PLACED : order.getStatus();
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
