package org.example.sclab6.user.telemetry;

import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.metrics.LongCounter;

public class UserMetrics {

    private static final AttributeKey<String> OUTCOME_KEY = AttributeKey.stringKey("outcome");

    private final LongCounter registrationsCounter;
    private final LongCounter loginsCounter;

    public UserMetrics(LongCounter registrationsCounter, LongCounter loginsCounter) {
        this.registrationsCounter = registrationsCounter;
        this.loginsCounter = loginsCounter;
    }

    public void recordRegistration() {
        registrationsCounter.add(1);
    }

    public void recordLogin(String outcome) {
        loginsCounter.add(1, Attributes.of(OUTCOME_KEY, outcome));
    }
}
