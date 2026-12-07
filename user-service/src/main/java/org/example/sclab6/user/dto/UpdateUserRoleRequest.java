package org.example.sclab6.user.dto;

import jakarta.validation.constraints.Pattern;

public record UpdateUserRoleRequest(
        @Pattern(regexp = "user|auditor|admin", message = "role must be one of: user, auditor, admin")
        String role
) {
}
