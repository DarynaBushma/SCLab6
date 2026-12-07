package org.example.sclab6.user.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.example.sclab6.user.dto.LoginRequest;
import org.example.sclab6.user.dto.LoginResponse;
import org.example.sclab6.user.dto.RegisterRequest;
import org.example.sclab6.user.dto.UpdateUserRoleRequest;
import org.example.sclab6.user.dto.UserDto;
import org.example.sclab6.user.security.AuthenticatedUser;
import org.example.sclab6.user.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    public ResponseEntity<UserDto> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(userService.login(request));
    }

    @GetMapping("/users")
    public ResponseEntity<List<UserDto>> getAllUsers(@AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(userService.getAllUsers(actor));
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<UserDto> getUserById(
            @PathVariable Long userId,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        return ResponseEntity.ok(userService.getUserById(userId, actor));
    }

    @PatchMapping("/user/{userId}/role")
    public ResponseEntity<UserDto> updateUserRole(
            @PathVariable Long userId,
            @Valid @RequestBody UpdateUserRoleRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        return ResponseEntity.ok(userService.updateRole(userId, request.role(), actor));
    }

    @DeleteMapping("/user/{userId}")
    public ResponseEntity<Void> deleteUser(
            @PathVariable Long userId,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        userService.deleteUser(userId, actor);
        return ResponseEntity.noContent().build();
    }
}
