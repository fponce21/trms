package com.francisco.trms.dtos;

import com.francisco.trms.models.Users;

/** What the API returns about a user. No password field exists, so the hash can never leak. */
public record UserResponse(Long id, String username, String email, String role) {

    public static UserResponse from(Users user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getEmail(), user.getRole());
    }
}
