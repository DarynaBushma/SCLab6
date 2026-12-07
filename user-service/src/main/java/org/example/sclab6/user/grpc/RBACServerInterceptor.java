package org.example.sclab6.user.grpc;

import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.grpc.Status;
import java.util.Map;
import java.util.Set;
import org.example.sclab6.user.security.AuthenticatedUser;
import org.example.sclab6.user.security.JwtService;

public class RBACServerInterceptor implements ServerInterceptor {

    public static final Metadata.Key<String> AUTHORIZATION_KEY =
            Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);

    private final Map<String, Set<String>> methodRolesMap;
    private final JwtService jwtService;

    public RBACServerInterceptor(Map<String, Set<String>> methodRolesMap, JwtService jwtService) {
        this.methodRolesMap = methodRolesMap;
        this.jwtService = jwtService;
    }

    @Override
    public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(
            ServerCall<ReqT, RespT> call,
            Metadata headers,
            ServerCallHandler<ReqT, RespT> next
    ) {
        String fullMethodName = call.getMethodDescriptor().getFullMethodName();
        Set<String> requiredRoles = methodRolesMap.get(fullMethodName);
        if (requiredRoles != null && !requiredRoles.isEmpty()) {
            String rawHeader = headers.get(AUTHORIZATION_KEY);
            if (!isAuthorized(rawHeader, requiredRoles)) {
                call.close(
                        Status.PERMISSION_DENIED.withDescription(
                                "Access denied by gRPC RBAC Interceptor"),
                        new Metadata()
                );
                return new ServerCall.Listener<>() {
                };
            }
        }
        return next.startCall(call, headers);
    }

    private boolean isAuthorized(String rawHeader, Set<String> requiredRoles) {
        if (rawHeader == null || rawHeader.isBlank()) {
            return false;
        }
        String token = rawHeader.startsWith("Bearer ")
                ? rawHeader.substring(7).trim()
                : rawHeader.trim();
        try {
            AuthenticatedUser user = jwtService.parseAccessToken(token);
            return user.roles().stream().anyMatch(requiredRoles::contains);
        } catch (Exception ex) {
            return false;
        }
    }
}
