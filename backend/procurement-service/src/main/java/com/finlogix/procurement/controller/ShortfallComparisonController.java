package com.finlogix.procurement.controller;

import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.security.RequireRoles;
import com.finlogix.procurement.dto.ShortfallItemDto;
import com.finlogix.procurement.dto.VendorComparisonOptionDto;
import com.finlogix.procurement.service.InventoryShortfallService;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public REST controller for quality-adjusted vendor comparisons on products
 * and active stock shortfalls.
 */
@RestController
public class ShortfallComparisonController {

    private final InventoryShortfallService shortfallService;

    public ShortfallComparisonController(InventoryShortfallService shortfallService) {
        this.shortfallService = shortfallService;
    }

    @GetMapping("/api/v1/products/{productId}/vendor-comparison")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_STOREKEEPER,
            RoleCode.ROLE_PROCUREMENT_CLERK})
    public ResponseEntity<List<VendorComparisonOptionDto>> getVendorComparison(@PathVariable UUID productId) {
        return ResponseEntity.ok(shortfallService.getVendorComparisonForProduct(productId));
    }

    @GetMapping("/api/v1/procurement/shortfall-comparison")
    @RequireRoles({RoleCode.ROLE_SHOP_OWNER, RoleCode.ROLE_ACCOUNTANT, RoleCode.ROLE_STOREKEEPER,
            RoleCode.ROLE_PROCUREMENT_CLERK})
    public ResponseEntity<List<ShortfallItemDto>> getShortfallComparison() {
        return ResponseEntity.ok(shortfallService.getShortfallsWithVendorComparison());
    }
}
