package org.example.sclab6.expense.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.example.sclab6.expense.dto.CategoryDto;
import org.example.sclab6.expense.dto.CreateCategoryRequest;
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
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CategoryController {

    private final ExpenseService expenseService;

    public CategoryController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @GetMapping("/category")
    public ResponseEntity<List<CategoryDto>> getCategories(@AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(expenseService.getCategories(actor));
    }

    @PostMapping("/category")
    public ResponseEntity<CategoryDto> createPersonalCategory(
            @Valid @RequestBody CreateCategoryRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(expenseService.createPersonalCategory(request, actor));
    }

    @PostMapping("/category/global")
    public ResponseEntity<CategoryDto> createGlobalCategory(
            @Valid @RequestBody CreateCategoryRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(expenseService.createGlobalCategory(request, actor));
    }

    @DeleteMapping("/category/{categoryId}")
    public ResponseEntity<Void> deleteCategory(
            @PathVariable Long categoryId,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        expenseService.deleteCategory(categoryId, actor);
        return ResponseEntity.noContent().build();
    }
}
