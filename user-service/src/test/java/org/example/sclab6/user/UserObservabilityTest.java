package org.example.sclab6.user;

import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.grpc.ManagedChannel;
import io.grpc.Metadata;
import io.grpc.Server;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.stub.MetadataUtils;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import io.opentelemetry.context.Scope;
import io.opentelemetry.context.propagation.ContextPropagators;
import io.opentelemetry.instrumentation.grpc.v1_6.GrpcTelemetry;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.metrics.SdkMeterProvider;
import io.opentelemetry.sdk.testing.exporter.InMemoryMetricReader;
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.example.sclab6.proto.AuthServiceGrpc;
import org.example.sclab6.proto.ValidateTokenRequest;
import org.example.sclab6.proto.ValidateTokenResponse;
import org.example.sclab6.user.grpc.AuthServiceImpl;
import org.example.sclab6.user.grpc.RBACServerInterceptor;
import org.example.sclab6.user.security.JwtService;
import org.example.sclab6.user.telemetry.GrpcMdcServerInterceptor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class UserObservabilityTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuthServiceImpl authServiceImpl;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private OpenTelemetry openTelemetry;

    @Autowired
    private InMemorySpanExporter spanExporter;

    @Autowired
    private InMemoryMetricReader metricReader;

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

    @Test
    void tracesAndMetricsPropagateAcrossHttpAndGrpc() throws Exception {
        spanExporter.reset();
        mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"daryna\",\"name\":\"Daryna\",\"password\":\"Pass1234!\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role", is("user")));

        MvcResult loginResult = mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"daryna\",\"password\":\"Pass1234!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode loginJson = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String token = loginJson.get("access_token").asText();

        String serverName = InProcessServerBuilder.generateName();
        GrpcTelemetry grpcTelemetry = GrpcTelemetry.create(openTelemetry);
        Server server = InProcessServerBuilder.forName(serverName)
                .directExecutor()
                .addService(authServiceImpl)
                .intercept(new RBACServerInterceptor(
                        Map.of("auth.AuthService/ValidateToken", Set.of("user", "auditor", "admin")),
                        jwtService))
                .intercept(new GrpcMdcServerInterceptor())
                .intercept(grpcTelemetry.newServerInterceptor())
                .build()
                .start();
        ManagedChannel channel = InProcessChannelBuilder.forName(serverName)
                .directExecutor()
                .intercept(grpcTelemetry.newClientInterceptor())
                .build();

        try {
            Span parentSpan = openTelemetry.getTracer("test").spanBuilder("caller-root").startSpan();
            String expectedTraceId = parentSpan.getSpanContext().getTraceId();
            try (Scope ignored = parentSpan.makeCurrent()) {
                Metadata metadata = new Metadata();
                metadata.put(RBACServerInterceptor.AUTHORIZATION_KEY, "Bearer " + token);
                AuthServiceGrpc.AuthServiceBlockingStub stub = AuthServiceGrpc.newBlockingStub(channel)
                        .withInterceptors(MetadataUtils.newAttachHeadersInterceptor(metadata));
                ValidateTokenResponse response = stub.validateToken(
                        ValidateTokenRequest.newBuilder().setToken(token).build());
                assertTrue(response.getIsValid());
            } finally {
                parentSpan.end();
            }

            List<SpanData> spans = spanExporter.getFinishedSpanItems();
            assertTrue(spans.stream().anyMatch(s ->
                    s.getTraceId().equals(expectedTraceId)
                            && s.getName().contains("ValidateToken")));
            assertTrue(metricReader.collectAllMetrics().stream()
                    .anyMatch(m -> m.getName().equals("user_registrations_total")));
            assertTrue(metricReader.collectAllMetrics().stream()
                    .anyMatch(m -> m.getName().equals("user_logins_total")));
            assertEquals(1, spans.stream().filter(s -> s.getName().equals("caller-root")).count());
        } finally {
            channel.shutdownNow();
            server.shutdownNow();
        }
    }
}
