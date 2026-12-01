package com.project.ecommerce.exception;

public class InsufficientStockException extends ConflictException {

    public InsufficientStockException(String productName, int available) {
        super(available <= 0
                ? "\"" + productName + "\" is out of stock"
                : "Only " + available + " unit(s) of \"" + productName + "\" available");
    }
}
