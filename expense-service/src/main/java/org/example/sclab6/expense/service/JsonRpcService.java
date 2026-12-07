package org.example.sclab6.expense.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.example.sclab6.expense.dto.AccountDto;
import org.example.sclab6.expense.dto.CreateAccountRequest;
import org.example.sclab6.expense.dto.CreateRecordRequest;
import org.example.sclab6.expense.dto.RecordDto;
import org.example.sclab6.expense.exception.BusinessException;
import org.example.sclab6.expense.exception.ForbiddenException;
import org.example.sclab6.expense.exception.ResourceNotFoundException;
import org.example.sclab6.expense.security.AuthenticatedUser;
import org.springframework.stereotype.Service;

@Service
public class JsonRpcService {

    private final ExpenseService expenseService;
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    public JsonRpcService(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    public JsonNode processRawPayload(String rawPayload, AuthenticatedUser actor) {
        JsonNode root;
        try {
            root = objectMapper.readTree(rawPayload);
        } catch (Exception ex) {
            return errorResponse(null, -32700, "Parse error");
        }

        if (root == null || (!root.isObject() && !root.isArray())) {
            return errorResponse(null, -32600, "Invalid Request");
        }

        if (root.isArray()) {
            if (root.isEmpty()) {
                return errorResponse(null, -32600, "Invalid Request");
            }
            ArrayNode batchResponse = objectMapper.createArrayNode();
            for (JsonNode item : root) {
                JsonNode singleResult = processSingleNode(item, actor);
                if (singleResult != null) {
                    batchResponse.add(singleResult);
                }
            }
            return batchResponse.isEmpty() ? null : batchResponse;
        }
        return processSingleNode(root, actor);
    }

    private JsonNode processSingleNode(JsonNode node, AuthenticatedUser actor) {
        if (!node.isObject()) {
            return errorResponse(null, -32600, "Invalid Request");
        }
        JsonNode idNode = node.get("id");
        boolean isNotification = !node.has("id") || idNode.isNull();

        JsonNode versionNode = node.get("jsonrpc");
        JsonNode methodNode = node.get("method");
        if (versionNode == null || !"2.0".equals(versionNode.asText())
                || methodNode == null || !methodNode.isTextual()) {
            return errorResponse(idNode, -32600, "Invalid Request");
        }

        String method = methodNode.asText();
        JsonNode params = node.get("params");

        try {
            Object result = dispatch(method, params, actor);
            if (isNotification) {
                return null;
            }
            ObjectNode response = objectMapper.createObjectNode();
            response.put("jsonrpc", "2.0");
            response.set("result", objectMapper.valueToTree(result));
            response.set("id", idNode);
            return response;
        } catch (MethodNotFoundException ex) {
            return isNotification ? null : errorResponse(idNode, -32601, ex.getMessage());
        } catch (InvalidParamsException ex) {
            return isNotification ? null : errorResponse(idNode, -32602, ex.getMessage());
        } catch (ForbiddenException ex) {
            return isNotification ? null : errorResponse(idNode, -32003, ex.getMessage());
        } catch (ResourceNotFoundException ex) {
            return isNotification ? null : errorResponse(idNode, -32004, ex.getMessage());
        } catch (BusinessException ex) {
            return isNotification ? null : errorResponse(idNode, -32000, ex.getMessage());
        }
    }

    private Object dispatch(String method, JsonNode params, AuthenticatedUser actor) {
        return switch (method) {
            case "create_record" -> handleCreateRecord(params, actor);
            case "get_records" -> handleGetRecords(params, actor);
            case "create_account" -> handleCreateAccount(params, actor);
            case "topup_account" -> handleTopUpAccount(params, actor);
            case "get_categories" -> expenseService.getCategories(actor);
            default -> throw new MethodNotFoundException("Method not found: " + method);
        };
    }

    private Map<String, Object> handleCreateRecord(JsonNode params, AuthenticatedUser actor) {
        if (params == null || !params.isObject()) {
            throw new InvalidParamsException("Invalid params: object expected");
        }
        Long userId = params.hasNonNull("user_id") ? params.get("user_id").asLong() : null;
        if (!params.hasNonNull("category_id") || !params.hasNonNull("amount")) {
            throw new InvalidParamsException("category_id and amount are required");
        }
        Long categoryId = params.get("category_id").asLong();
        Long accountId = params.hasNonNull("account_id") ? params.get("account_id").asLong() : null;
        BigDecimal amount = params.get("amount").decimalValue();
        if (amount.compareTo(new BigDecimal("0.01")) < 0) {
            throw new InvalidParamsException("amount must be at least 0.01");
        }
        RecordDto created = expenseService.createRecord(
                new CreateRecordRequest(userId, categoryId, accountId, amount), actor, "jsonrpc");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("record_id", created.id());
        result.put("status", "created");
        result.put("remaining_balance", created.remainingBalance());
        return result;
    }

    private Object handleGetRecords(JsonNode params, AuthenticatedUser actor) {
        if (params == null || !params.isObject()) {
            throw new InvalidParamsException("Invalid params: object expected");
        }
        Long userId = params.hasNonNull("user_id") ? params.get("user_id").asLong() : null;
        Long categoryId = params.hasNonNull("category_id") ? params.get("category_id").asLong() : null;
        return expenseService.filterRecords(userId, categoryId, actor);
    }

    private AccountDto handleCreateAccount(JsonNode params, AuthenticatedUser actor) {
        Long userId = params != null && params.hasNonNull("user_id") ? params.get("user_id").asLong() : null;
        BigDecimal balance = params != null && params.hasNonNull("balance")
                ? params.get("balance").decimalValue()
                : BigDecimal.ZERO;
        if (balance.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidParamsException("balance must not be negative");
        }
        return expenseService.createAccount(new CreateAccountRequest(userId, balance), actor);
    }

    private AccountDto handleTopUpAccount(JsonNode params, AuthenticatedUser actor) {
        if (params == null || !params.hasNonNull("account_id") || !params.hasNonNull("amount")) {
            throw new InvalidParamsException("account_id and amount are required");
        }
        Long accountId = params.get("account_id").asLong();
        BigDecimal amount = params.get("amount").decimalValue();
        if (amount.compareTo(new BigDecimal("0.01")) < 0) {
            throw new InvalidParamsException("amount must be at least 0.01");
        }
        return expenseService.topUpAccount(accountId, amount, actor);
    }

    private ObjectNode errorResponse(JsonNode idNode, int code, String message) {
        ObjectNode response = objectMapper.createObjectNode();
        response.put("jsonrpc", "2.0");
        ObjectNode error = objectMapper.createObjectNode();
        error.put("code", code);
        error.put("message", message);
        response.set("error", error);
        response.set("id", idNode == null ? objectMapper.nullNode() : idNode);
        return response;
    }

    private static final class MethodNotFoundException extends RuntimeException {
        private MethodNotFoundException(String message) {
            super(message);
        }
    }

    private static final class InvalidParamsException extends RuntimeException {
        private InvalidParamsException(String message) {
            super(message);
        }
    }
}
