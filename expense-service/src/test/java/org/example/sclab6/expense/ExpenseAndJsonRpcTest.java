package org.example.sclab6.expense;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;
import org.example.sclab6.expense.security.AuthenticatedUser;
import org.example.sclab6.expense.security.TokenValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ExpenseAndJsonRpcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TokenValidator tokenValidator;

    @BeforeEach
    void setupTokens() {
        when(tokenValidator.validateToken("user-token"))
                .thenReturn(Optional.of(new AuthenticatedUser(1L, List.of("user"))));
        when(tokenValidator.validateToken("admin-token"))
                .thenReturn(Optional.of(new AuthenticatedUser(99L, List.of("admin"))));
    }

    @Test
    void jsonRpcSupportsSingleAndBatchRequestsWithAccountDeduction() throws Exception {
        mockMvc.perform(post("/category/global")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer admin-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Food\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/category")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer user-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Coffee\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/account")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer user-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"balance\":200.00}"))
                .andExpect(status().isCreated());

        // Single JSON-RPC 2.0 call
        String singleRpc = """
                {
                  "jsonrpc": "2.0",
                  "method": "create_record",
                  "params": {"user_id": 1, "category_id": 1, "amount": 50.00},
                  "id": 10
                }
                """;
        mockMvc.perform(post("/rpc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer user-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(singleRpc))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jsonrpc", is("2.0")))
                .andExpect(jsonPath("$.id", is(10)))
                .andExpect(jsonPath("$.result.status", is("created")))
                .andExpect(jsonPath("$.result.remaining_balance", is(150.00)));

        // Batch JSON-RPC 2.0 call
        String batchRpc = """
                [
                  {
                    "jsonrpc": "2.0",
                    "method": "create_record",
                    "params": {"user_id": 1, "category_id": 1, "amount": 100.0},
                    "id": 1
                  },
                  {
                    "jsonrpc": "2.0",
                    "method": "create_record",
                    "params": {"user_id": 1, "category_id": 2, "amount": 45.5},
                    "id": 2
                  }
                ]
                """;
        mockMvc.perform(post("/rpc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer user-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batchRpc))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id", is(1)))
                .andExpect(jsonPath("$[0].result.status", is("created")))
                .andExpect(jsonPath("$[1].id", is(2)))
                .andExpect(jsonPath("$[1].result.remaining_balance", is(4.50)));
    }
}
