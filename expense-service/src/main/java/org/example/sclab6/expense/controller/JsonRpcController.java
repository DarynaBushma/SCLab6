package org.example.sclab6.expense.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.sclab6.expense.security.AuthenticatedUser;
import org.example.sclab6.expense.service.JsonRpcService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class JsonRpcController {

    private final JsonRpcService jsonRpcService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public JsonRpcController(JsonRpcService jsonRpcService) {
        this.jsonRpcService = jsonRpcService;
    }

    @PostMapping(
            value = "/rpc",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<String> handleRpc(
            @RequestBody String rawPayload,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) throws JsonProcessingException {
        JsonNode result = jsonRpcService.processRawPayload(rawPayload, actor);
        if (result == null) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .body(objectMapper.writeValueAsString(result));
    }
}
