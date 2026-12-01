package com.project.ecommerce.dto;

import com.project.ecommerce.entity.User;

/** What the API reveals about a user. Deliberately has no password field. */
public record UserResponse(Long id, String name, String email, String role) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole());
    }
}
