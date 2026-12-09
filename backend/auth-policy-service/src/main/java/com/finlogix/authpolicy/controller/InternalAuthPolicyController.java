package com.finlogix.authpolicy.controller;

import com.finlogix.authpolicy.service.ShopPolicyService;
import com.finlogix.authpolicy.service.UserService;
import com.finlogix.common.dto.internal.InternalPolicySnapshotDto;
import com.finlogix.common.dto.internal.InternalUserSummaryDto;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Internal inter-service HTTP endpoints protected by
 * {@code X-Internal-Service-Key} via {@code InternalServiceAuthInterceptor}.
 */
@RestController
@RequestMapping("/internal/v1")
public class InternalAuthPolicyController {

    private final ShopPolicyService shopPolicyService;
    private final UserService userService;

    public InternalAuthPolicyController(ShopPolicyService shopPolicyService, UserService userService) {
        this.shopPolicyService = shopPolicyService;
        this.userService = userService;
    }

    @GetMapping("/policy")
    public ResponseEntity<InternalPolicySnapshotDto> getInternalPolicy() {
        return ResponseEntity.ok(shopPolicyService.getInternalPolicySnapshot());
    }

    @GetMapping("/users/{userId}")
    public ResponseEntity<InternalUserSummaryDto> getInternalUser(@PathVariable UUID userId) {
        return ResponseEntity.ok(userService.getInternalUserSummary(userId));
    }
}
