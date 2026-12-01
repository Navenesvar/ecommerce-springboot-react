package com.project.ecommerce.service;

import java.util.UUID;

import org.springframework.stereotype.Service;

import com.project.ecommerce.entity.PaymentMethod;
import com.project.ecommerce.entity.PaymentStatus;

/**
 * Simulated gateway for development: no money moves and no card data is handled.
 * Cash on delivery stays PENDING; CARD and UPI are "approved" immediately.
 */
@Service
public class MockPaymentService implements PaymentService {

    @Override
    public PaymentResult charge(Long userId, double amount, PaymentMethod method) {

        if (method == PaymentMethod.COD) {
            return new PaymentResult(true, PaymentStatus.PENDING, null, "Pay on delivery");
        }

        return new PaymentResult(
                true,
                PaymentStatus.PAID,
                "MOCK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                "Payment approved (simulated)");
    }

    @Override
    public PaymentResult refund(String reference, double amount) {
        return new PaymentResult(true, PaymentStatus.REFUNDED, reference, "Refund processed (simulated)");
    }
}
