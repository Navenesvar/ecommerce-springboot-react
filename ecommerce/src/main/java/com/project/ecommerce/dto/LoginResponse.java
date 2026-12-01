package com.project.ecommerce.dto;

public record LoginResponse(String token, String name, String email, String role) {
}
