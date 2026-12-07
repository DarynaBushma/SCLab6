package org.example.sclab6.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "username is required")
        @Size(min = 3, max = 64, message = "username must be between 3 and 64 characters")
        String username,
        @NotBlank(message = "name is required")
        String name,
        @NotBlank(message = "password is required")
        @Size(min = 6, max = 128, message = "password must be at least 6 characters")
        String password
) {
}
