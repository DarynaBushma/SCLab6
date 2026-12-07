package org.example.sclab6.expense.security;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Metadata;
import io.grpc.stub.MetadataUtils;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.instrumentation.grpc.v1_6.GrpcTelemetry;
import jakarta.annotation.PreDestroy;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import org.example.sclab6.expense.telemetry.ExpenseMetrics;
import org.example.sclab6.proto.AuthServiceGrpc;
import org.example.sclab6.proto.ValidateTokenRequest;
import org.example.sclab6.proto.ValidateTokenResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class GrpcTokenValidator implements TokenValidator {

    private static final Metadata.Key<String> AUTHORIZATION_KEY =
            Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);

    private final ManagedChannel channel;
    private final AuthServiceGrpc.AuthServiceBlockingStub stub;
    private final ExpenseMetrics expenseMetrics;

    public GrpcTokenValidator(
            @Value("${app.user-service.grpc-host:localhost}") String host,
            @Value("${app.user-service.grpc-port:9090}") int port,
            OpenTelemetry openTelemetry,
            ExpenseMetrics expenseMetrics
    ) {
        GrpcTelemetry grpcTelemetry = GrpcTelemetry.create(openTelemetry);
        this.channel = ManagedChannelBuilder.forAddress(host, port)
                .usePlaintext()
                .intercept(grpcTelemetry.newClientInterceptor())
                .build();
        this.stub = AuthServiceGrpc.newBlockingStub(channel);
        this.expenseMetrics = expenseMetrics;
    }

    @Override
    public Optional<AuthenticatedUser> validateToken(String token) {
        long startNanos = System.nanoTime();
        Metadata metadata = new Metadata();
        metadata.put(AUTHORIZATION_KEY, "Bearer " + token);
        AuthServiceGrpc.AuthServiceBlockingStub callStub = stub
                .withDeadlineAfter(5, TimeUnit.SECONDS)
                .withInterceptors(MetadataUtils.newAttachHeadersInterceptor(metadata));
        try {
            ValidateTokenResponse response = callStub.validateToken(
                    ValidateTokenRequest.newBuilder().setToken(token).build()
            );
            if (!response.getIsValid()) {
                return Optional.empty();
            }
            return Optional.of(new AuthenticatedUser(
                    Long.parseLong(response.getUserId()),
                    response.getRolesList()
            ));
        } catch (Exception ex) {
            return Optional.empty();
        } finally {
            double durationMs = (System.nanoTime() - startNanos) / 1_000_000.0;
            expenseMetrics.recordGrpcValidationDuration(durationMs);
        }
    }

    @PreDestroy
    public void shutdown() {
        channel.shutdown();
    }
}
