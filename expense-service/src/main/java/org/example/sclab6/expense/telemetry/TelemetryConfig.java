package org.example.sclab6.expense.telemetry;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.metrics.DoubleHistogram;
import io.opentelemetry.api.metrics.LongCounter;
import io.opentelemetry.api.metrics.Meter;
import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import io.opentelemetry.context.propagation.ContextPropagators;
import io.opentelemetry.exporter.otlp.metrics.OtlpGrpcMetricExporter;
import io.opentelemetry.exporter.otlp.trace.OtlpGrpcSpanExporter;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.metrics.SdkMeterProvider;
import io.opentelemetry.sdk.metrics.SdkMeterProviderBuilder;
import io.opentelemetry.sdk.metrics.export.PeriodicMetricReader;
import io.opentelemetry.sdk.resources.Resource;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.SdkTracerProviderBuilder;
import io.opentelemetry.sdk.trace.export.BatchSpanProcessor;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TelemetryConfig {

    @Bean(destroyMethod = "close")
    @ConditionalOnMissingBean(OpenTelemetry.class)
    public OpenTelemetrySdk openTelemetry(
            @Value("${spring.application.name:expense-service}") String serviceName,
            @Value("${app.telemetry.otlp-endpoint:http://otel-collector:4317}") String otlpEndpoint,
            @Value("${app.telemetry.otlp-enabled:true}") boolean otlpEnabled
    ) {
        Resource resource = Resource.getDefault().merge(
                Resource.create(Attributes.of(AttributeKey.stringKey("service.name"), serviceName))
        );
        SdkTracerProviderBuilder tracerBuilder = SdkTracerProvider.builder().setResource(resource);
        SdkMeterProviderBuilder meterBuilder = SdkMeterProvider.builder().setResource(resource);

        if (otlpEnabled) {
            OtlpGrpcSpanExporter spanExporter = OtlpGrpcSpanExporter.builder()
                    .setEndpoint(otlpEndpoint)
                    .build();
            tracerBuilder.addSpanProcessor(BatchSpanProcessor.builder(spanExporter).build());

            OtlpGrpcMetricExporter metricExporter = OtlpGrpcMetricExporter.builder()
                    .setEndpoint(otlpEndpoint)
                    .build();
            meterBuilder.registerMetricReader(
                    PeriodicMetricReader.builder(metricExporter)
                            .setInterval(Duration.ofSeconds(10))
                            .build()
            );
        }

        return OpenTelemetrySdk.builder()
                .setTracerProvider(tracerBuilder.build())
                .setMeterProvider(meterBuilder.build())
                .setPropagators(ContextPropagators.create(W3CTraceContextPropagator.getInstance()))
                .build();
    }

    @Bean
    public ExpenseMetrics expenseMetrics(OpenTelemetry openTelemetry) {
        Meter meter = openTelemetry.getMeter("org.example.sclab6.expense");
        LongCounter created = meter.counterBuilder("expense_records_created_total")
                .setDescription("Total expense records created")
                .build();
        LongCounter rejected = meter.counterBuilder("expense_records_rejected_total")
                .setDescription("Total expense records rejected")
                .build();
        DoubleHistogram amountHistogram = meter.histogramBuilder("expense_amount")
                .setDescription("Distribution of expense amounts")
                .build();
        DoubleHistogram grpcDurationHistogram = meter.histogramBuilder("grpc_auth_validation_duration_ms")
                .setDescription("Latency of gRPC token validation in milliseconds")
                .setUnit("ms")
                .build();
        return new ExpenseMetrics(created, rejected, amountHistogram, grpcDurationHistogram);
    }
}
