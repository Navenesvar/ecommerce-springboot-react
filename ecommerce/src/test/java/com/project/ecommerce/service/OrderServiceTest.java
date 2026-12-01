package com.project.ecommerce.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.project.ecommerce.dto.OrderRequest;
import com.project.ecommerce.dto.OrderResponse;
import com.project.ecommerce.dto.PageResponse;
import com.project.ecommerce.entity.Cart;
import com.project.ecommerce.entity.Order;
import com.project.ecommerce.entity.OrderItem;
import com.project.ecommerce.entity.OrderStatus;
import com.project.ecommerce.entity.PaymentMethod;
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

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private CartRepository cartRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private PaymentService paymentService;

    @Mock
    private CurrentUser currentUser;

    private OrderService service;

    private User user;
    private Product product;
    private Cart cart;

    @BeforeEach
    void setUp() {
        service = new OrderService(orderRepository, cartRepository, productRepository, paymentService, currentUser);

        user = new User();
        user.setId(4L);
        user.setEmail("naven@gmail.com");

        product = new Product();
        product.setId(1L);
        product.setName("Laptop");
        product.setPrice(75000.0);
        product.setStock(10);

        cart = new Cart();
        cart.setId(1L);
        cart.setUserId(4L);
        cart.setQuantity(2);
        cart.setProduct(product);
    }

    private static OrderRequest request(PaymentMethod method) {
        return new OrderRequest("12 Beach Road, Chennai", method);
    }

    private static PaymentResult cod() {
        return new PaymentResult(true, PaymentStatus.PENDING, null, "Pay on delivery");
    }

    // ---------------------------------------------------------------- placing orders

    @Test
    void placeOrderUsesOnlyTheCurrentUsersCartAndEmptiesOnlyThat() {
        when(currentUser.get()).thenReturn(user);
        when(cartRepository.findByUserIdOrderByIdAsc(4L)).thenReturn(List.of(cart));
        when(productRepository.decreaseStock(1L, 2)).thenReturn(1);
        when(paymentService.charge(4L, 150000.0, PaymentMethod.COD)).thenReturn(cod());
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderResponse response = service.placeOrder(request(PaymentMethod.COD));

        assertEquals(150000.0, response.totalAmount());
        assertEquals(OrderStatus.PLACED, response.status());
        assertEquals(PaymentStatus.PENDING, response.paymentStatus());
        assertNotNull(response.items());
        assertEquals(1, response.items().size());
        assertEquals("Laptop", response.items().get(0).productName());
        assertEquals(2, response.items().get(0).quantity());

        ArgumentCaptor<Order> saved = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(saved.capture());
        assertEquals(4L, saved.getValue().getUserId());

        // Never the whole table: that was the original bug.
        verify(cartRepository).deleteAll(List.of(cart));
        verify(cartRepository, never()).deleteAll();
        verify(cartRepository, never()).findAll();
    }

    @Test
    void cardPaymentMarksTheOrderPaid() {
        when(currentUser.get()).thenReturn(user);
        when(cartRepository.findByUserIdOrderByIdAsc(4L)).thenReturn(List.of(cart));
        when(productRepository.decreaseStock(1L, 2)).thenReturn(1);
        when(paymentService.charge(4L, 150000.0, PaymentMethod.CARD))
                .thenReturn(new PaymentResult(true, PaymentStatus.PAID, "MOCK-1", "ok"));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderResponse response = service.placeOrder(request(PaymentMethod.CARD));

        assertEquals(OrderStatus.PAID, response.status());
        assertEquals(PaymentStatus.PAID, response.paymentStatus());
    }

    @Test
    void placeOrderWithEmptyCartIsRejected() {
        when(currentUser.get()).thenReturn(user);
        when(cartRepository.findByUserIdOrderByIdAsc(4L)).thenReturn(List.of());

        assertThrows(BadRequestException.class, () -> service.placeOrder(request(PaymentMethod.COD)));

        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void placeOrderFailsWhenStockRunsOutAndSavesNothing() {
        when(currentUser.get()).thenReturn(user);
        when(cartRepository.findByUserIdOrderByIdAsc(4L)).thenReturn(List.of(cart));
        when(productRepository.decreaseStock(1L, 2)).thenReturn(0);

        assertThrows(InsufficientStockException.class, () -> service.placeOrder(request(PaymentMethod.COD)));

        verify(orderRepository, never()).save(any(Order.class));
        verify(cartRepository, never()).deleteAll(anyList());
    }

    @Test
    void placeOrderFailsWhenPaymentIsDeclinedAndKeepsTheCart() {
        when(currentUser.get()).thenReturn(user);
        when(cartRepository.findByUserIdOrderByIdAsc(4L)).thenReturn(List.of(cart));
        when(productRepository.decreaseStock(1L, 2)).thenReturn(1);
        when(paymentService.charge(4L, 150000.0, PaymentMethod.CARD))
                .thenReturn(new PaymentResult(false, PaymentStatus.FAILED, null, "Card declined"));

        PaymentFailedException ex = assertThrows(PaymentFailedException.class,
                () -> service.placeOrder(request(PaymentMethod.CARD)));

        assertEquals("Card declined", ex.getMessage());
        verify(orderRepository, never()).save(any(Order.class));
        verify(cartRepository, never()).deleteAll(anyList());
    }

    @Test
    void totalIsCalculatedByTheServerFromCurrentPrices() {
        Product cheap = new Product();
        cheap.setId(2L);
        cheap.setName("Pen");
        cheap.setPrice(0.1);
        cheap.setStock(100);
        Cart penCart = new Cart();
        penCart.setId(2L);
        penCart.setUserId(4L);
        penCart.setQuantity(3);
        penCart.setProduct(cheap);

        when(currentUser.get()).thenReturn(user);
        when(cartRepository.findByUserIdOrderByIdAsc(4L)).thenReturn(List.of(cart, penCart));
        when(productRepository.decreaseStock(anyLong(), anyInt())).thenReturn(1);
        when(paymentService.charge(eq(4L), anyDouble(), eq(PaymentMethod.COD))).thenReturn(cod());
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderResponse response = service.placeOrder(request(PaymentMethod.COD));

        // 2 * 75000 + 3 * 0.1 = 150000.30 (rounded to 2 decimals, no floating point drift)
        assertEquals(150000.3, response.totalAmount());
    }

    // ---------------------------------------------------------------- reading orders

    @Test
    void getMyOrdersQueriesByTheCurrentUserOnly() {
        Order order = new Order();
        order.setId(9L);
        order.setUserId(4L);
        order.setStatus(OrderStatus.PLACED);
        order.setTotalAmount(10.0);

        when(currentUser.get()).thenReturn(user);
        when(orderRepository.findByUserId(eq(4L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(order)));

        PageResponse<OrderResponse> result = service.getMyOrders(0, 10);

        assertEquals(1, result.totalElements());
        assertEquals(9L, result.content().get(0).id());
    }

    @Test
    void getMyOrderOfAnotherUserIsNotFound() {
        when(currentUser.get()).thenReturn(user);
        when(orderRepository.findByIdAndUserId(77L, 4L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.getMyOrder(77L));
    }

    // ---------------------------------------------------------------- cancel / status

    private Order paidOrderWithOneItem() {
        OrderItem item = new OrderItem();
        item.setProductId(1L);
        item.setProductName("Laptop");
        item.setUnitPrice(75000.0);
        item.setQuantity(2);

        Order order = new Order();
        order.setId(9L);
        order.setUserId(4L);
        order.setStatus(OrderStatus.PAID);
        order.setPaymentStatus(PaymentStatus.PAID);
        order.setPaymentReference("MOCK-1");
        order.setTotalAmount(150000.0);
        order.addItem(item);
        return order;
    }

    @Test
    void cancellingRestoresStockAndRefundsAPaidOrder() {
        Order order = paidOrderWithOneItem();
        when(currentUser.get()).thenReturn(user);
        when(orderRepository.findByIdAndUserId(9L, 4L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderResponse response = service.cancelMyOrder(9L);

        assertEquals(OrderStatus.CANCELLED, response.status());
        assertEquals(PaymentStatus.REFUNDED, response.paymentStatus());
        verify(productRepository).increaseStock(1L, 2);
        verify(paymentService).refund("MOCK-1", 150000.0);
    }

    @Test
    void shippedOrderCannotBeCancelled() {
        Order order = paidOrderWithOneItem();
        order.setStatus(OrderStatus.SHIPPED);
        when(currentUser.get()).thenReturn(user);
        when(orderRepository.findByIdAndUserId(9L, 4L)).thenReturn(Optional.of(order));

        assertThrows(ConflictException.class, () -> service.cancelMyOrder(9L));

        verify(productRepository, never()).increaseStock(anyLong(), anyInt());
    }

    @Test
    void adminCanMoveAnOrderForward() {
        Order order = paidOrderWithOneItem();
        when(orderRepository.findById(9L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderResponse response = service.updateStatus(9L, OrderStatus.SHIPPED);

        assertEquals(OrderStatus.SHIPPED, response.status());
    }

    @Test
    void deliveringACashOnDeliveryOrderMarksItPaid() {
        Order order = paidOrderWithOneItem();
        order.setStatus(OrderStatus.SHIPPED);
        order.setPaymentStatus(PaymentStatus.PENDING);
        when(orderRepository.findById(9L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderResponse response = service.updateStatus(9L, OrderStatus.DELIVERED);

        assertEquals(PaymentStatus.PAID, response.paymentStatus());
    }

    @Test
    void orderStatusCannotGoBackwards() {
        Order order = paidOrderWithOneItem();
        order.setStatus(OrderStatus.SHIPPED);
        when(orderRepository.findById(9L)).thenReturn(Optional.of(order));

        assertThrows(ConflictException.class, () -> service.updateStatus(9L, OrderStatus.PAID));
    }
}
