package com.finlogix.authpolicy.controller;

import com.finlogix.authpolicy.dto.RoleResponse;
import com.finlogix.authpolicy.service.RoleService;
import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.security.RequireRoles;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Staff RBAC role catalog endpoint.
 */
@RestController
@RequestMapping("/api/v1/roles")
@RequireRoles({RoleCode.ROLE_SHOP_OWNER})
public class RoleController {

    private final RoleService roleService;

    public RoleController(RoleService roleService) {
        this.roleService = roleService;
    }

    @GetMapping
    public ResponseEntity<List<RoleResponse>> listRoles() {
        return ResponseEntity.ok(roleService.getAllRoles());
    }
}
