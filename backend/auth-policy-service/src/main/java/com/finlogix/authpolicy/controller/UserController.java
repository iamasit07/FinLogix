package com.finlogix.authpolicy.controller;

import com.finlogix.authpolicy.dto.CreateUserRequest;
import com.finlogix.authpolicy.dto.UpdateUserRequest;
import com.finlogix.authpolicy.dto.UpdateUserStatusRequest;
import com.finlogix.authpolicy.dto.UserResponse;
import com.finlogix.authpolicy.service.UserService;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.security.RequireRoles;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Single-shop staff management REST controller restricted to Level 1 Shop
 * Owners ({@code ROLE_SHOP_OWNER}).
 */
@RestController
@RequestMapping("/api/v1/users")
@RequireRoles({RoleCode.ROLE_SHOP_OWNER})
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public ResponseEntity<List<UserResponse>> listUsers() {
        return ResponseEntity.ok(userService.getAllUsers());
    }

    @GetMapping("/{userId}")
    public ResponseEntity<UserResponse> getUser(@PathVariable UUID userId) {
        return ResponseEntity.ok(userService.getUserById(userId));
    }

    @PostMapping
    public ResponseEntity<UserResponse> createUser(@Valid @RequestBody CreateUserRequest request, ActorContext actor) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.createUser(request, actor));
    }

    @PutMapping("/{userId}")
    public ResponseEntity<UserResponse> updateUser(@PathVariable UUID userId,
            @Valid @RequestBody UpdateUserRequest request, ActorContext actor) {
        return ResponseEntity.ok(userService.updateUser(userId, request, actor));
    }

    @PatchMapping("/{userId}/status")
    public ResponseEntity<UserResponse> updateUserStatus(@PathVariable UUID userId,
            @Valid @RequestBody UpdateUserStatusRequest request, ActorContext actor) {
        return ResponseEntity.ok(userService.updateUserStatus(userId, request.status(), actor));
    }

    @PostMapping("/{userId}/roles/{roleCode}")
    public ResponseEntity<UserResponse> assignRole(@PathVariable UUID userId, @PathVariable RoleCode roleCode,
            ActorContext actor) {
        return ResponseEntity.ok(userService.assignRole(userId, roleCode, actor));
    }

    @DeleteMapping("/{userId}/roles/{roleCode}")
    public ResponseEntity<UserResponse> revokeRole(@PathVariable UUID userId, @PathVariable RoleCode roleCode,
            ActorContext actor) {
        return ResponseEntity.ok(userService.revokeRole(userId, roleCode, actor));
    }
}
