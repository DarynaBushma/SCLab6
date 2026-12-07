package org.example.sclab6.user;

import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.grpc.ManagedChannel;
import io.grpc.Metadata;
import io.grpc.Server;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.stub.MetadataUtils;
import java.util.Map;
import java.util.Set;
import org.example.sclab6.proto.AuthServiceGrpc;
import org.example.sclab6.proto.ValidateTokenRequest;
import org.example.sclab6.proto.ValidateTokenResponse;
import org.example.sclab6.user.grpc.AuthServiceImpl;
import org.example.sclab6.user.grpc.RBACServerInterceptor;
import org.example.sclab6.user.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class UserServiceAndGrpcTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuthServiceImpl authServiceImpl;

    @Autowired
    private JwtService jwtService;

    @Test
    void grpcValidateTokenAndRbacInterceptorEnforceAuthorization() throws Exception {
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
        String expectedUserId = loginJson.get("user_id").asText();

        String serverName = InProcessServerBuilder.generateName();
        RBACServerInterceptor interceptor = new RBACServerInterceptor(
                Map.of("auth.AuthService/ValidateToken", Set.of("user", "auditor", "admin")),
                jwtService
        );
        Server server = InProcessServerBuilder.forName(serverName)
                .directExecutor()
                .addService(authServiceImpl)
                .intercept(interceptor)
                .build()
                .start();
        ManagedChannel channel = InProcessChannelBuilder.forName(serverName)
                .directExecutor()
                .build();

        try {
            AuthServiceGrpc.AuthServiceBlockingStub unauthStub = AuthServiceGrpc.newBlockingStub(channel);
            StatusRuntimeException denied = assertThrows(StatusRuntimeException.class, () ->
                    unauthStub.validateToken(ValidateTokenRequest.newBuilder().setToken(token).build()));
            assertEquals(Status.Code.PERMISSION_DENIED, denied.getStatus().getCode());

            Metadata metadata = new Metadata();
            metadata.put(RBACServerInterceptor.AUTHORIZATION_KEY, "Bearer " + token);
            AuthServiceGrpc.AuthServiceBlockingStub authStub = unauthStub
                    .withInterceptors(MetadataUtils.newAttachHeadersInterceptor(metadata));
            ValidateTokenResponse response = authStub.validateToken(
                    ValidateTokenRequest.newBuilder().setToken(token).build());
            assertTrue(response.getIsValid());
            assertEquals(expectedUserId, response.getUserId());
            assertEquals("user", response.getRoles(0));
        } finally {
            channel.shutdownNow();
            server.shutdownNow();
        }
    }
}
