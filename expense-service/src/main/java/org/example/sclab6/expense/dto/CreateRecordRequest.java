package org.example.sclab6.expense.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record CreateRecordRequest(
        @JsonProperty("user_id") Long userId,
        @JsonProperty("category_id")
        @NotNull(message = "category_id is required")
        Long categoryId,
        @JsonProperty("account_id") Long accountId,
        @NotNull(message = "amount is required")
        @DecimalMin(value = "0.01", message = "amount must be at least 0.01")
        BigDecimal amount
) {
}
