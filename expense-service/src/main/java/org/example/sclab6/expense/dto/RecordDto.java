package org.example.sclab6.expense.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record RecordDto(
        Long id,
        @JsonProperty("user_id") Long userId,
        @JsonProperty("category_id") Long categoryId,
        @JsonProperty("account_id") Long accountId,
        @JsonProperty("created_at") Instant createdAt,
        BigDecimal amount,
        @JsonProperty("remaining_balance") BigDecimal remainingBalance
) {
}
