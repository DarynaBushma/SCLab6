package org.example.sclab6.expense.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.example.sclab6.expense.dto.CreateRecordRequest;
import org.example.sclab6.expense.dto.RecordDto;
import org.example.sclab6.expense.security.AuthenticatedUser;
import org.example.sclab6.expense.service.ExpenseService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/record")
public class RecordController {

    private final ExpenseService expenseService;

    public RecordController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @PostMapping
    public ResponseEntity<RecordDto> createRecord(
            @Valid @RequestBody CreateRecordRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(expenseService.createRecord(request, actor));
    }

    @GetMapping("/{recordId}")
    public ResponseEntity<RecordDto> getRecordById(
            @PathVariable Long recordId,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        return ResponseEntity.ok(expenseService.getRecordById(recordId, actor));
    }

    @DeleteMapping("/{recordId}")
    public ResponseEntity<Void> deleteRecord(
            @PathVariable Long recordId,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        expenseService.deleteRecord(recordId, actor);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    public ResponseEntity<List<RecordDto>> filterRecords(
            @RequestParam(name = "user_id", required = false) Long userId,
            @RequestParam(name = "category_id", required = false) Long categoryId,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        return ResponseEntity.ok(expenseService.filterRecords(userId, categoryId, actor));
    }
}
