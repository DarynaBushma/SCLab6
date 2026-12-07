package org.example.sclab6.expense.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMin;
import java.math.BigDecimal;

public record CreateAccountRequest(
        @JsonProperty("user_id") Long userId,
        @DecimalMin(value = "0.00", message = "balance must not be negative")
        BigDecimal balance
) {
}
