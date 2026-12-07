package org.example.sclab6.expense.telemetry;

import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.metrics.DoubleHistogram;
import io.opentelemetry.api.metrics.LongCounter;

public class ExpenseMetrics {

    private static final AttributeKey<String> CHANNEL_KEY = AttributeKey.stringKey("channel");
    private static final AttributeKey<String> REASON_KEY = AttributeKey.stringKey("reason");

    private final LongCounter recordsCreatedCounter;
    private final LongCounter recordsRejectedCounter;
    private final DoubleHistogram expenseAmountHistogram;
    private final DoubleHistogram grpcAuthDurationHistogram;

    public ExpenseMetrics(
            LongCounter recordsCreatedCounter,
            LongCounter recordsRejectedCounter,
            DoubleHistogram expenseAmountHistogram,
            DoubleHistogram grpcAuthDurationHistogram
    ) {
        this.recordsCreatedCounter = recordsCreatedCounter;
        this.recordsRejectedCounter = recordsRejectedCounter;
        this.expenseAmountHistogram = expenseAmountHistogram;
        this.grpcAuthDurationHistogram = grpcAuthDurationHistogram;
    }

    public void recordExpenseCreated(String channel, double amount) {
        recordsCreatedCounter.add(1, Attributes.of(CHANNEL_KEY, channel));
        expenseAmountHistogram.record(amount, Attributes.of(CHANNEL_KEY, channel));
    }

    public void recordExpenseRejected(String reason) {
        recordsRejectedCounter.add(1, Attributes.of(REASON_KEY, reason));
    }

    public void recordGrpcValidationDuration(double durationMs) {
        grpcAuthDurationHistogram.record(durationMs);
    }
}
