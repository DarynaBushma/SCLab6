package org.example.sclab6.expense.security;

import java.util.Optional;

public interface TokenValidator {

    Optional<AuthenticatedUser> validateToken(String token);
}
