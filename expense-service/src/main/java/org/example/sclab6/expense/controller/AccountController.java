package org.example.sclab6.expense.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.example.sclab6.expense.dto.AccountDto;
import org.example.sclab6.expense.dto.CreateAccountRequest;
import org.example.sclab6.expense.dto.TopUpAccountRequest;
import org.example.sclab6.expense.exception.BusinessException;
import org.example.sclab6.expense.security.AuthenticatedUser;
import org.example.sclab6.expense.service.ExpenseService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AccountController {

    private final ExpenseService expenseService;

    public AccountController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @PostMapping("/account")
    public ResponseEntity<AccountDto> createAccount(
            @Valid @RequestBody CreateAccountRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(expenseService.createAccount(request, actor));
    }

    @GetMapping("/account/{accountId}")
    public ResponseEntity<AccountDto> getAccountById(
            @PathVariable Long accountId,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        return ResponseEntity.ok(expenseService.getAccountById(accountId, actor));
    }

    @GetMapping("/accounts")
    public ResponseEntity<List<AccountDto>> getAccounts(
            @RequestParam(name = "user_id", required = false) Long userId,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        return ResponseEntity.ok(expenseService.getAccounts(userId, actor));
    }

    @PostMapping("/account/{accountId}/topup")
    public ResponseEntity<AccountDto> topUpByPath(
            @PathVariable Long accountId,
            @Valid @RequestBody TopUpAccountRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        return ResponseEntity.ok(expenseService.topUpAccount(accountId, request.amount(), actor));
    }

    @PostMapping("/account/topup")
    public ResponseEntity<AccountDto> topUpByBody(
            @Valid @RequestBody TopUpAccountRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        if (request.accountId() == null) {
            throw new BusinessException("invalid_request", "account_id is required");
        }
        return ResponseEntity.ok(expenseService.topUpAccount(request.accountId(), request.amount(), actor));
    }
}
