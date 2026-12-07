package org.example.sclab6.expense.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

public record AccountDto(
        Long id,
        @JsonProperty("user_id") Long userId,
        BigDecimal balance
) {
}
