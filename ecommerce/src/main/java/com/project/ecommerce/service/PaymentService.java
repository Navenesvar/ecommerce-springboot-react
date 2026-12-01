package com.project.ecommerce.service;

import com.project.ecommerce.entity.PaymentMethod;

/**
 * Payment gateway abstraction. {@link MockPaymentService} is the only implementation; to take
 * real money, add an implementation backed by a provider such as Razorpay or Stripe and
 * make it the active bean. OrderService does not need to change.
 */
public interface PaymentService {

    PaymentResult charge(Long userId, double amount, PaymentMethod method);

    PaymentResult refund(String reference, double amount);
}
