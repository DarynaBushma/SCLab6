package org.example.sclab6.expense.security;

import java.util.List;

public record AuthenticatedUser(Long userId, List<String> roles) {

    public boolean hasRole(String role) {
        return roles != null && roles.contains(role);
    }

    public boolean isAdmin() {
        return hasRole("admin");
    }

    public boolean isAuditor() {
        return hasRole("auditor");
    }
}
