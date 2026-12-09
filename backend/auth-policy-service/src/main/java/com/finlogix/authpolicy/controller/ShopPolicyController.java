package com.finlogix.authpolicy.controller;

import com.finlogix.authpolicy.dto.ShopPolicyResponse;
import com.finlogix.authpolicy.dto.UpdateShopPolicyRequest;
import com.finlogix.authpolicy.service.ShopPolicyService;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.security.ActorContext;
import com.finlogix.common.security.RequireRoles;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public REST controller for reading and updating the singleton
 * {@code shop_policies} configuration.
 */
@RestController
@RequestMapping("/api/v1/policy")
public class ShopPolicyController {

    private final ShopPolicyService shopPolicyService;

    public ShopPolicyController(ShopPolicyService shopPolicyService) {
        this.shopPolicyService = shopPolicyService;
    }

    @GetMapping
    public ResponseEntity<ShopPolicyResponse> getPolicy() {
        return ResponseEntity.ok(shopPolicyService.getPolicy());
    }

    @PutMapping
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT})
    public ResponseEntity<ShopPolicyResponse> updatePolicy(@Valid @RequestBody UpdateShopPolicyRequest request,
            ActorContext actor) {
        return ResponseEntity.ok(shopPolicyService.updatePolicy(request, actor));
    }
}
