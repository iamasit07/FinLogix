package com.finlogix.authpolicy.controller;

import com.finlogix.authpolicy.dto.LoginRequest;
import com.finlogix.authpolicy.dto.LoginResponse;
import com.finlogix.authpolicy.dto.UserResponse;
import com.finlogix.authpolicy.service.AuthService;
import com.finlogix.common.security.ActorContext;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public authentication and current-actor endpoints.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(ActorContext actor) {
        return ResponseEntity.ok(authService.getCurrentUser(actor));
    }
}
