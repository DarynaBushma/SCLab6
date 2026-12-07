package org.example.sclab6.expense;

import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import io.opentelemetry.context.propagation.ContextPropagators;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.metrics.SdkMeterProvider;
import io.opentelemetry.sdk.testing.exporter.InMemoryMetricReader;
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import java.util.List;
import java.util.Optional;
import org.example.sclab6.expense.security.AuthenticatedUser;
import org.example.sclab6.expense.security.TokenValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ExpenseObservabilityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InMemorySpanExporter spanExporter;

    @Autowired
    private InMemoryMetricReader metricReader;

    @MockitoBean
    private TokenValidator tokenValidator;

    @TestConfiguration
    static class InMemoryOtelConfig {

        @Bean
        InMemorySpanExporter inMemorySpanExporter() {
            return InMemorySpanExporter.create();
        }

        @Bean
        InMemoryMetricReader inMemoryMetricReader() {
            return InMemoryMetricReader.create();
        }

        @Bean
        @Primary
        OpenTelemetry testOpenTelemetry(
                InMemorySpanExporter spanExporter,
                InMemoryMetricReader metricReader
        ) {
            SdkTracerProvider tracerProvider = SdkTracerProvider.builder()
                    .addSpanProcessor(SimpleSpanProcessor.create(spanExporter))
                    .build();
            SdkMeterProvider meterProvider = SdkMeterProvider.builder()
                    .registerMetricReader(metricReader)
                    .build();
            return OpenTelemetrySdk.builder()
                    .setTracerProvider(tracerProvider)
                    .setMeterProvider(meterProvider)
                    .setPropagators(ContextPropagators.create(W3CTraceContextPropagator.getInstance()))
                    .build();
        }
    }

    @BeforeEach
    void setupTokens() {
        when(tokenValidator.validateToken("user-token"))
                .thenReturn(Optional.of(new AuthenticatedUser(1L, List.of("user"))));
        when(tokenValidator.validateToken("admin-token"))
                .thenReturn(Optional.of(new AuthenticatedUser(99L, List.of("admin"))));
    }

    @Test
    void extractsW3cTraceParentAndRecordsCustomExpenseMetrics() throws Exception {
        spanExporter.reset();
        String incomingTraceId = "4bf92f3577b34da6a3ce929d0e0e4736";
        String traceParent = "00-" + incomingTraceId + "-00f067aa0ba902b7-01";

        mockMvc.perform(post("/category/global")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer admin-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Food\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/account")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer user-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"balance\":100.00}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/record")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer user-token")
                        .header("traceparent", traceParent)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category_id\":1,\"amount\":40.00}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.remaining_balance", is(60.00)));

        mockMvc.perform(post("/record")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer user-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category_id\":1,\"amount\":500.00}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("insufficient_funds")));

        List<SpanData> spans = spanExporter.getFinishedSpanItems();
        assertTrue(spans.stream().anyMatch(s -> s.getTraceId().equals(incomingTraceId)));
        assertEquals(1, metricReader.collectAllMetrics().stream()
                .filter(m -> m.getName().equals("expense_records_created_total")).count());
        assertEquals(1, metricReader.collectAllMetrics().stream()
                .filter(m -> m.getName().equals("expense_records_rejected_total")).count());
        assertEquals(1, metricReader.collectAllMetrics().stream()
                .filter(m -> m.getName().equals("expense_amount")).count());
    }
}
