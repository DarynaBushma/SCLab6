package org.example.sclab6.user.grpc;

import io.grpc.stub.StreamObserver;
import org.example.sclab6.proto.AuthServiceGrpc;
import org.example.sclab6.proto.ValidateTokenRequest;
import org.example.sclab6.proto.ValidateTokenResponse;
import org.example.sclab6.user.repository.UserRepository;
import org.example.sclab6.user.security.AuthenticatedUser;
import org.example.sclab6.user.security.JwtService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class AuthServiceImpl extends AuthServiceGrpc.AuthServiceImplBase {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    private final JwtService jwtService;
    private final UserRepository userRepository;

    public AuthServiceImpl(JwtService jwtService, UserRepository userRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    public void validateToken(
            ValidateTokenRequest request,
            StreamObserver<ValidateTokenResponse> responseObserver
    ) {
        ValidateTokenResponse.Builder response = ValidateTokenResponse.newBuilder();
        try {
            AuthenticatedUser user = jwtService.parseAccessToken(request.getToken());
            boolean exists = userRepository.existsById(user.userId());
            if (exists) {
                log.info("gRPC ValidateToken succeeded userId={} roles={}", user.userId(), user.roles());
                response.setIsValid(true)
                        .setUserId(String.valueOf(user.userId()))
                        .addAllRoles(user.roles());
            } else {
                log.warn("gRPC ValidateToken failed: user not found userId={}", user.userId());
                response.setIsValid(false);
            }
        } catch (Exception ex) {
            log.warn("gRPC ValidateToken failed: invalid token");
            response.setIsValid(false);
        }
        responseObserver.onNext(response.build());
        responseObserver.onCompleted();
    }
}
