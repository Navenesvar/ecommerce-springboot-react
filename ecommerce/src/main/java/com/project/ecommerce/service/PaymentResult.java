package com.project.ecommerce.service;

import com.project.ecommerce.entity.PaymentStatus;

public record PaymentResult(boolean success, PaymentStatus status, String reference, String message) {
}
